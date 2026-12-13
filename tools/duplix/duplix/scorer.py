"""Sparse IDF vector similarity and evidence-calibrated duplicate scoring."""

from __future__ import annotations

import math
from collections import Counter
from collections.abc import Sequence
from dataclasses import dataclass

from duplix.config import DuplixConfig
from duplix.diagnostics import compare_diagnostics
from duplix.models import DuplicateCandidate, EvidenceItem, PreparedIssue

BROAD_CONCEPTS: frozenset[str] = frozenset({"cx_crash", "cx_broken", "cx_playback", "cx_track", "cx_audio"})


def _token_ngrams(tokens: tuple[str, ...], max_n: int = 2) -> list[str]:
    features = list(tokens)
    if max_n >= 2 and len(tokens) >= 2:
        features.extend(f"{tokens[i]}_{tokens[i + 1]}" for i in range(len(tokens) - 1))
    return features


def _build_idf(documents: Sequence[Sequence[str]]) -> dict[str, float]:
    doc_count = len(documents)
    if doc_count == 0:
        return {}
    effective_n = max(doc_count, 16)
    df: Counter[str] = Counter()
    for doc in documents:
        for term in set(doc):
            df[term] += 1
    return {term: math.log((1.0 + effective_n) / (1.0 + freq)) + 1.0 for term, freq in df.items()}


def _to_sparse_vector(terms: Sequence[str], idf: dict[str, float]) -> dict[str, float]:
    if not terms:
        return {}
    counts = Counter(terms)
    weights: dict[str, float] = {}
    norm_sq = 0.0
    for term, count in counts.items():
        term_idf = idf.get(term)
        if term_idf is None:
            continue
        weight = (1.0 + math.log(count)) * term_idf
        weights[term] = weight
        norm_sq += weight * weight
    if norm_sq <= 0.0:
        return {}
    inv_norm = 1.0 / math.sqrt(norm_sq)
    return {term: weight * inv_norm for term, weight in weights.items()}


def _sparse_cosine(left: dict[str, float], right: dict[str, float]) -> float:
    if not left or not right:
        return 0.0
    if len(left) > len(right):
        left, right = right, left
    dot = sum(weight * right.get(term, 0.0) for term, weight in left.items())
    return max(0.0, min(1.0, dot))


def _lexical_features(prepared: PreparedIssue) -> list[str]:
    title_feats = _token_ngrams(prepared.title_tokens, max_n=2)
    body_feats = _token_ngrams(prepared.body_tokens, max_n=2)
    return [*title_feats, *title_feats, *body_feats]


def _concept_features(prepared: PreparedIssue) -> list[str]:
    concepts = list(prepared.concept_tokens)
    ordered_unique = list(dict.fromkeys(concepts))
    if len(ordered_unique) >= 2:
        for idx in range(len(ordered_unique) - 1):
            pair = tuple(sorted((ordered_unique[idx], ordered_unique[idx + 1])))
            if pair[0] != pair[1]:
                concepts.append(f"{pair[0]}+{pair[1]}")
    return concepts


def _platform_penalty(query: PreparedIssue, candidate: PreparedIssue) -> float:
    concrete = {"android", "windows", "linux"}
    if query.platform in concrete and candidate.platform in concrete and query.platform != candidate.platform:
        return 0.18
    return 0.0


def _channel_scores(docs: Sequence[Sequence[str]], candidate_count: int) -> list[float]:
    idf = _build_idf(docs)
    query_vector = _to_sparse_vector(docs[0], idf)
    return [
        _sparse_cosine(query_vector, _to_sparse_vector(doc, idf)) for doc in docs[1 : candidate_count + 1]
    ]


@dataclass(frozen=True)
class _TextSimilarity:
    lexical: float
    concept: float
    title_overlap: float
    shared_concept_count: int
    prose: float
    cross_lingual: float


def _cross_lingual_score(
    shared: set[str], specific: set[str], concept: float, lexical: float, characters: float
) -> float:
    if len(shared) < 3 or len(specific) < 2 or concept < 0.68:
        return 0.0
    density_bonus = min(0.12, 0.03 * len(specific))
    return min(0.92, 0.76 * concept + 0.14 * max(lexical, characters) + density_bonus)


def _text_similarity(
    query: PreparedIssue, candidate: PreparedIssue, channels: tuple[float, float, float, float]
) -> _TextSimilarity:
    title, lexical, concept, characters = channels
    if len(query.title_tokens) >= 4 and len(candidate.title_tokens) >= 4:
        lexical = max(lexical, 0.62 * title + 0.38 * lexical)
    shared = set(query.concept_tokens).intersection(candidate.concept_tokens)
    specific = shared - BROAD_CONCEPTS
    if len(shared) < 2 or (len(shared) == 2 and not specific):
        concept *= 0.35

    query_title = set(query.title_tokens)
    candidate_title = set(candidate.title_tokens)
    title_overlap = 0.0
    if query_title and candidate_title:
        title_overlap = len(query_title & candidate_title) / len(query_title | candidate_title)

    enhanced_lexical = max(lexical, 0.75 * lexical + 0.25 * characters)
    prose = 0.68 * enhanced_lexical + 0.32 * concept
    if title_overlap >= 0.50 and lexical >= 0.35:
        prose = min(1.0, prose + 0.10 * title_overlap)

    cross_lingual = _cross_lingual_score(shared, specific, concept, lexical, characters)
    return _TextSimilarity(lexical, concept, title_overlap, len(shared), prose, cross_lingual)


def _is_pure_crash(issue: PreparedIssue) -> bool:
    return not issue.clean_title and len(issue.body_tokens) < 4


def _raw_confidence(
    query: PreparedIssue, candidate: PreparedIssue, diagnosis: float, text: _TextSimilarity
) -> float:
    if _is_pure_crash(query) or _is_pure_crash(candidate):
        return diagnosis
    text_confidence = max(text.prose, text.cross_lingual)
    if diagnosis >= 0.80:
        return max(diagnosis, 0.72 * diagnosis + 0.28 * text_confidence)
    if diagnosis > 0.0:
        return max(text_confidence, 0.55 * text_confidence + 0.45 * diagnosis)
    return text_confidence


def _match_evidence(text: _TextSimilarity, diagnosis: float, reason: str) -> tuple[EvidenceItem, ...]:
    evidence: list[EvidenceItem] = []
    if diagnosis > 0.0 and reason:
        evidence.append(EvidenceItem("diagnostics", round(diagnosis, 3), reason))
    if text.lexical >= 0.35:
        label = "matching title and description" if text.title_overlap >= 0.45 else "matching symptoms"
        evidence.append(EvidenceItem("lexical", round(text.lexical, 3), label))
    if text.shared_concept_count >= 3 and text.concept >= 0.60:
        evidence.append(EvidenceItem("concepts", round(text.concept, 3), "matching behavior"))
    return tuple(evidence)


def _primary_reason(text: _TextSimilarity, diagnosis: float, reason: str) -> str:
    if diagnosis >= 0.68 and reason:
        return reason
    if text.title_overlap >= 0.50 and text.lexical >= 0.45:
        return "matching description"
    if text.cross_lingual >= text.prose and text.shared_concept_count >= 3:
        return "same reported behavior"
    return "similar symptoms"


def _score_candidate(
    query: PreparedIssue, candidate: PreparedIssue, channels: tuple[float, float, float, float]
) -> DuplicateCandidate | None:
    kinds = {query.issue_kind, candidate.issue_kind}
    if "ambiguous" in kinds or ("feature" in kinds and len(kinds) > 1):
        return None

    text = _text_similarity(query, candidate, channels)
    diagnosis, divergence, reason = compare_diagnostics(query.diagnostics, candidate.diagnostics)
    platform_penalty = 0.0 if diagnosis >= 0.82 else _platform_penalty(query, candidate)
    total_penalty = min(0.80, divergence + platform_penalty)
    raw_confidence = _raw_confidence(query, candidate, diagnosis, text)
    confidence = max(0.0, min(0.99, raw_confidence - total_penalty))
    if divergence >= 0.50:
        confidence = min(confidence, 0.35)
    if confidence <= 0.05:
        return None

    return DuplicateCandidate(
        issue=candidate.record,
        confidence=round(confidence, 4),
        evidence=_match_evidence(text, diagnosis, reason),
        primary_reason=(
            "similar feature request"
            if query.issue_kind == "feature"
            else _primary_reason(text, diagnosis, reason)
        ),
        lexical_score=round(text.lexical, 4),
        concept_score=round(text.concept, 4),
        diagnostic_score=round(diagnosis, 4),
        divergence_penalty=round(total_penalty, 4),
    )


def rank_candidates(
    query: PreparedIssue,
    candidates: Sequence[PreparedIssue],
    config: DuplixConfig,
    background_corpus: Sequence[PreparedIssue] = (),
) -> list[DuplicateCandidate]:
    if not candidates:
        return []
    if (
        query.meaningful_term_count < config.thresholds.min_meaningful_terms
        and not query.diagnostics.has_specific_culprit
    ):
        return []

    all_docs = [query, *candidates, *background_corpus]
    count = len(candidates)
    title_scores = _channel_scores([_token_ngrams(item.title_tokens) for item in all_docs], count)
    lexical_scores = _channel_scores([_lexical_features(item) for item in all_docs], count)
    concept_scores = _channel_scores([_concept_features(item) for item in all_docs], count)
    character_scores = _channel_scores([item.char_grams for item in all_docs], count)
    results: list[DuplicateCandidate] = []
    for candidate, title, lexical, concept, characters in zip(
        candidates, title_scores, lexical_scores, concept_scores, character_scores, strict=True
    ):
        result = _score_candidate(query, candidate, (title, lexical, concept, characters))
        if result is not None:
            results.append(result)
    results.sort(key=lambda item: (item.confidence, -item.issue.number), reverse=True)
    return results


def select_top_matches(
    ranked: Sequence[DuplicateCandidate],
    config: DuplixConfig,
) -> tuple[DuplicateCandidate, ...]:
    if not ranked:
        return ()
    lead = ranked[0]
    if lead.confidence < config.thresholds.comment_confidence:
        return ()

    selected = [lead]
    for extra in ranked[1:]:
        if len(selected) >= config.thresholds.max_matches:
            break
        if extra.confidence >= config.thresholds.related_confidence:
            selected.append(extra)
    return tuple(selected)
