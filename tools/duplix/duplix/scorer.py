"""Sparse IDF vector similarity and evidence-calibrated duplicate scoring."""

from __future__ import annotations

import math
from collections import Counter
from collections.abc import Sequence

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

    title_docs = [_token_ngrams(item.title_tokens, max_n=2) for item in all_docs]
    lexical_docs = [_lexical_features(item) for item in all_docs]
    concept_docs = [_concept_features(item) for item in all_docs]
    char_docs = [list(item.char_grams) for item in all_docs]

    title_idf = _build_idf(title_docs)
    lexical_idf = _build_idf(lexical_docs)
    concept_idf = _build_idf(concept_docs)
    char_idf = _build_idf(char_docs)

    query_ttl_vec = _to_sparse_vector(title_docs[0], title_idf)
    query_lex_vec = _to_sparse_vector(lexical_docs[0], lexical_idf)
    query_con_vec = _to_sparse_vector(concept_docs[0], concept_idf)
    query_chr_vec = _to_sparse_vector(char_docs[0], char_idf)
    query_distinct_concepts = set(query.concept_tokens)
    query_title_set = set(query.title_tokens)

    results: list[DuplicateCandidate] = []

    for offset, cand in enumerate(candidates, start=1):
        cand_ttl_vec = _to_sparse_vector(title_docs[offset], title_idf)
        cand_lex_vec = _to_sparse_vector(lexical_docs[offset], lexical_idf)
        cand_con_vec = _to_sparse_vector(concept_docs[offset], concept_idf)
        cand_chr_vec = _to_sparse_vector(char_docs[offset], char_idf)

        ttl_sim = _sparse_cosine(query_ttl_vec, cand_ttl_vec)
        full_lex_sim = _sparse_cosine(query_lex_vec, cand_lex_vec)
        lex_sim = (
            max(full_lex_sim, 0.62 * ttl_sim + 0.38 * full_lex_sim)
            if len(query.title_tokens) >= 4 and len(cand.title_tokens) >= 4
            else full_lex_sim
        )
        con_sim = _sparse_cosine(query_con_vec, cand_con_vec)
        chr_sim = _sparse_cosine(query_chr_vec, cand_chr_vec)

        shared_concepts = query_distinct_concepts & set(cand.concept_tokens)
        specific_concepts = shared_concepts - BROAD_CONCEPTS
        if len(shared_concepts) < 2 or (len(shared_concepts) == 2 and not specific_concepts):
            effective_con_sim = con_sim * 0.35
        else:
            effective_con_sim = con_sim

        diag_sim, diag_divergence, diag_reason = compare_diagnostics(
            query.diagnostics,
            cand.diagnostics,
        )
        plat_penalty = 0.0 if diag_sim >= 0.82 else _platform_penalty(query, cand)
        total_penalty = min(0.80, diag_divergence + plat_penalty)

        title_overlap = 0.0
        cand_title_set = set(cand.title_tokens)
        if query_title_set and cand_title_set:
            title_overlap = len(query_title_set & cand_title_set) / len(query_title_set | cand_title_set)

        enhanced_lex = max(lex_sim, 0.75 * lex_sim + 0.25 * chr_sim)
        prose_similarity = 0.68 * enhanced_lex + 0.32 * effective_con_sim
        if title_overlap >= 0.50 and lex_sim >= 0.35:
            prose_similarity = min(1.0, prose_similarity + 0.10 * title_overlap)

        cross_lingual_bridge = 0.0
        if len(shared_concepts) >= 3 and len(specific_concepts) >= 2 and effective_con_sim >= 0.68:
            concept_density_bonus = min(0.12, 0.03 * len(specific_concepts))
            cross_lingual_bridge = min(
                0.92,
                0.76 * effective_con_sim + 0.14 * max(lex_sim, chr_sim) + concept_density_bonus,
            )

        text_confidence = max(prose_similarity, cross_lingual_bridge)

        query_is_pure_crash = not query.clean_title and len(query.body_tokens) < 4
        cand_is_pure_crash = not cand.clean_title and len(cand.body_tokens) < 4

        if query_is_pure_crash or cand_is_pure_crash:
            raw_confidence = diag_sim
        elif diag_sim >= 0.80:
            raw_confidence = max(diag_sim, 0.72 * diag_sim + 0.28 * text_confidence)
        elif diag_sim > 0.0:
            raw_confidence = max(text_confidence, 0.55 * text_confidence + 0.45 * diag_sim)
        else:
            raw_confidence = text_confidence

        confidence = max(0.0, min(0.99, raw_confidence - total_penalty))
        if diag_divergence >= 0.50:
            confidence = min(confidence, 0.35)

        if confidence <= 0.05:
            continue

        evidence: list[EvidenceItem] = []
        if diag_sim > 0.0 and diag_reason:
            evidence.append(EvidenceItem("diagnostics", round(diag_sim, 3), diag_reason))
        if lex_sim >= 0.35:
            label = "matching title and description" if title_overlap >= 0.45 else "matching symptoms"
            evidence.append(EvidenceItem("lexical", round(lex_sim, 3), label))
        if len(shared_concepts) >= 3 and effective_con_sim >= 0.60:
            evidence.append(EvidenceItem("concepts", round(effective_con_sim, 3), "matching behavior"))

        if diag_sim >= 0.68 and diag_reason:
            primary_reason = diag_reason
        elif title_overlap >= 0.50 and lex_sim >= 0.45:
            primary_reason = "matching description"
        elif cross_lingual_bridge >= prose_similarity and len(shared_concepts) >= 3:
            primary_reason = "same reported behavior"
        else:
            primary_reason = "similar symptoms"

        results.append(
            DuplicateCandidate(
                issue=cand.record,
                confidence=round(confidence, 4),
                evidence=tuple(evidence),
                primary_reason=primary_reason,
                lexical_score=round(lex_sim, 4),
                concept_score=round(effective_con_sim, 4),
                diagnostic_score=round(diag_sim, 4),
                divergence_penalty=round(total_penalty, 4),
            )
        )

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
