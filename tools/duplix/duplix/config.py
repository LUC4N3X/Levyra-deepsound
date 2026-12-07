"""Centralized configuration loading and validation for DupliX."""

from __future__ import annotations

import json
import os
import tomllib
from dataclasses import dataclass, field, replace
from pathlib import Path
from typing import Any

DEFAULT_IGNORED_SECTIONS: frozenset[str] = frozenset(
    {
        "before submitting",
        "pre-submission checklist",
        "required pre-submission checklist",
        "bug submission checklist",
        "checklist",
        "platform",
        "affected area",
        "category",
        "reproduction frequency",
        "reproducibility",
        "how often does it happen",
        "version",
        "app version",
        "installation source",
        "release channel",
        "system information",
        "device model",
        "android version",
        "network and region",
        "screenshots or recordings",
        "screenshots or screen recordings",
        "visual evidence",
        "hardware evidence",
    }
)

DEFAULT_LOG_SECTION_PREFIXES: tuple[str, ...] = (
    "logs",
    "error details",
    "crash report",
    "stack trace",
    "diagnostic report",
    "puredirect diagnostic report",
)

DEFAULT_BOILERPLATE_PHRASES: tuple[str, ...] = (
    "do not delete these logs",
    "remove any remaining personal information before publishing",
    "this preview is shortened to fit the github link",
    "replace the issue description with the complete copied report before submitting",
    "do not delete the logs",
    "please describe what you were doing immediately before the crash",
    "please describe what you expected to happen",
    "please select how often this happens",
    "please select where you installed",
    "sensitive patterns have been removed. please review the report before publishing it",
    (
        "stream urls, request headers, cookies, tokens, proof-of-origin values "
        "and api keys are intentionally excluded"
    ),
    "no network or resolver snapshot captured",
    "recent playback errors: none recorded",
    "this report captures an uncaught java/kotlin exception",
    "this report was rebuilt from the android exit record on the next launch",
)


class DuplixConfigError(ValueError):
    """Raised when configuration values are invalid or out of safe bounds."""


@dataclass(frozen=True)
class ThresholdConfig:
    comment_confidence: float = 0.68
    related_confidence: float = 0.58
    strong_diagnostic_confidence: float = 0.78
    min_meaningful_terms: int = 5
    max_matches: int = 3


@dataclass(frozen=True)
class HistoryConfig:
    include_open: bool = True
    include_closed: bool = True
    closed_lookback_days: int = 120
    max_open_issues: int = 500
    max_closed_issues: int = 400
    only_match_older: bool = True


@dataclass(frozen=True)
class ExclusionConfig:
    ignore_labels: frozenset[str] = field(
        default_factory=lambda: frozenset(
            {"not a duplicate", "wontfix", "invalid", "security", "pinned", "tracking"}
        )
    )
    skip_candidate_labels: frozenset[str] = field(
        default_factory=lambda: frozenset({"duplicate", "invalid", "spam"})
    )
    ignore_authors: frozenset[str] = field(default_factory=frozenset)
    ignore_bots: bool = True
    ignore_title_prefixes: tuple[str, ...] = ("[meta]", "[tracking]", "[rfc]")


@dataclass(frozen=True)
class CommentConfig:
    duplicate_label: str = "possible duplicate"
    label_color: str = "fbca04"
    label_description: str = "May already be tracked in another issue"
    update_existing: bool = True
    remove_label_when_unmatched: bool = True
    retract_comment_when_unmatched: bool = True
    include_candidate_titles: bool = False
    max_comments_per_run: int = 15
    dry_run: bool = False
    header_text: str = "This may already be tracked in:"
    footer_text: str = (
        "If your case has a different cause or setup, reply with what differs so it stays tracked separately."
    )
    retracted_text: str = (
        "Updated details no longer match an earlier report closely enough to flag "
        "this as a possible duplicate."
    )


@dataclass(frozen=True)
class TemplateConfig:
    ignored_sections: frozenset[str] = field(default_factory=lambda: DEFAULT_IGNORED_SECTIONS)
    log_section_prefixes: tuple[str, ...] = DEFAULT_LOG_SECTION_PREFIXES
    boilerplate_phrases: tuple[str, ...] = DEFAULT_BOILERPLATE_PHRASES
    app_package_prefixes: tuple[str, ...] = ()
    custom_synonyms: dict[str, str] = field(default_factory=dict)


@dataclass(frozen=True)
class SecurityConfig:
    allowed_api_hosts: frozenset[str] = field(default_factory=lambda: frozenset({"api.github.com"}))
    max_title_chars: int = 512
    max_body_chars: int = 131072
    trusted_bot_logins: frozenset[str] = field(default_factory=lambda: frozenset({"github-actions[bot]"}))


@dataclass(frozen=True)
class CacheConfig:
    enabled: bool = True
    ttl_seconds: int = 86400
    max_entries: int = 1200
    max_bytes: int = 8 * 1024 * 1024


@dataclass(frozen=True)
class DuplixConfig:
    thresholds: ThresholdConfig = field(default_factory=ThresholdConfig)
    history: HistoryConfig = field(default_factory=HistoryConfig)
    exclusions: ExclusionConfig = field(default_factory=ExclusionConfig)
    comments: CommentConfig = field(default_factory=CommentConfig)
    templates: TemplateConfig = field(default_factory=TemplateConfig)
    security: SecurityConfig = field(default_factory=SecurityConfig)
    cache: CacheConfig = field(default_factory=CacheConfig)


def _expect_mapping(raw: Any, section: str) -> dict[str, Any]:
    if raw is None:
        return {}
    if not isinstance(raw, dict):
        raise DuplixConfigError(f"Section {section!r} must be a table/object.")
    return raw


def _float_in_unit_interval(value: Any, field_name: str, *, allow_one: bool = False) -> float:
    if isinstance(value, bool) or not isinstance(value, (int, float)):
        raise DuplixConfigError(f"{field_name} must be a number.")
    parsed = float(value)
    upper_ok = parsed <= 1.0 if allow_one else parsed < 1.0
    if not (parsed > 0.0 and upper_ok):
        raise DuplixConfigError(f"{field_name} must be between 0 and 1 (got {value!r}).")
    return parsed


def _positive_int(value: Any, field_name: str, *, minimum: int = 1, maximum: int = 1_000_000) -> int:
    if isinstance(value, bool) or not isinstance(value, int):
        raise DuplixConfigError(f"{field_name} must be an integer.")
    if not (minimum <= value <= maximum):
        raise DuplixConfigError(f"{field_name} must be between {minimum} and {maximum}.")
    return value


def _string_list(value: Any, field_name: str, *, lower: bool = True) -> list[str]:
    if not isinstance(value, list) or not all(isinstance(item, str) for item in value):
        raise DuplixConfigError(f"{field_name} must be a list of strings.")
    cleaned = [item.strip().casefold() if lower else item.strip() for item in value if item.strip()]
    return cleaned


def parse_config_mapping(raw: dict[str, Any]) -> DuplixConfig:
    thresholds_raw = _expect_mapping(raw.get("thresholds"), "thresholds")
    history_raw = _expect_mapping(raw.get("history"), "history")
    exclusions_raw = _expect_mapping(raw.get("exclusions"), "exclusions")
    comments_raw = _expect_mapping(raw.get("comments"), "comments")
    templates_raw = _expect_mapping(raw.get("templates"), "templates")
    security_raw = _expect_mapping(raw.get("security"), "security")
    cache_raw = _expect_mapping(raw.get("cache"), "cache")

    defaults = DuplixConfig()

    comment_conf = (
        _float_in_unit_interval(thresholds_raw["comment_confidence"], "thresholds.comment_confidence")
        if "comment_confidence" in thresholds_raw
        else defaults.thresholds.comment_confidence
    )
    related_conf = (
        _float_in_unit_interval(thresholds_raw["related_confidence"], "thresholds.related_confidence")
        if "related_confidence" in thresholds_raw
        else min(defaults.thresholds.related_confidence, comment_conf)
    )
    if related_conf > comment_conf:
        raise DuplixConfigError("thresholds.related_confidence cannot exceed thresholds.comment_confidence.")

    thresholds = ThresholdConfig(
        comment_confidence=comment_conf,
        related_confidence=related_conf,
        strong_diagnostic_confidence=(
            _float_in_unit_interval(
                thresholds_raw["strong_diagnostic_confidence"],
                "thresholds.strong_diagnostic_confidence",
            )
            if "strong_diagnostic_confidence" in thresholds_raw
            else defaults.thresholds.strong_diagnostic_confidence
        ),
        min_meaningful_terms=(
            _positive_int(
                thresholds_raw["min_meaningful_terms"],
                "thresholds.min_meaningful_terms",
                minimum=2,
                maximum=50,
            )
            if "min_meaningful_terms" in thresholds_raw
            else defaults.thresholds.min_meaningful_terms
        ),
        max_matches=(
            _positive_int(
                thresholds_raw["max_matches"],
                "thresholds.max_matches",
                minimum=1,
                maximum=3,
            )
            if "max_matches" in thresholds_raw
            else defaults.thresholds.max_matches
        ),
    )

    history = HistoryConfig(
        include_open=bool(history_raw.get("include_open", defaults.history.include_open)),
        include_closed=bool(history_raw.get("include_closed", defaults.history.include_closed)),
        closed_lookback_days=(
            _positive_int(
                history_raw["closed_lookback_days"],
                "history.closed_lookback_days",
                minimum=1,
                maximum=3650,
            )
            if "closed_lookback_days" in history_raw
            else defaults.history.closed_lookback_days
        ),
        max_open_issues=(
            _positive_int(
                history_raw["max_open_issues"],
                "history.max_open_issues",
                minimum=10,
                maximum=5000,
            )
            if "max_open_issues" in history_raw
            else defaults.history.max_open_issues
        ),
        max_closed_issues=(
            _positive_int(
                history_raw["max_closed_issues"],
                "history.max_closed_issues",
                minimum=0,
                maximum=5000,
            )
            if "max_closed_issues" in history_raw
            else defaults.history.max_closed_issues
        ),
        only_match_older=bool(history_raw.get("only_match_older", defaults.history.only_match_older)),
    )

    exclusions = ExclusionConfig(
        ignore_labels=(
            frozenset(_string_list(exclusions_raw["ignore_labels"], "exclusions.ignore_labels"))
            if "ignore_labels" in exclusions_raw
            else defaults.exclusions.ignore_labels
        ),
        skip_candidate_labels=(
            frozenset(
                _string_list(
                    exclusions_raw["skip_candidate_labels"],
                    "exclusions.skip_candidate_labels",
                )
            )
            if "skip_candidate_labels" in exclusions_raw
            else defaults.exclusions.skip_candidate_labels
        ),
        ignore_authors=(
            frozenset(_string_list(exclusions_raw["ignore_authors"], "exclusions.ignore_authors"))
            if "ignore_authors" in exclusions_raw
            else defaults.exclusions.ignore_authors
        ),
        ignore_bots=bool(exclusions_raw.get("ignore_bots", defaults.exclusions.ignore_bots)),
        ignore_title_prefixes=(
            tuple(
                _string_list(
                    exclusions_raw["ignore_title_prefixes"],
                    "exclusions.ignore_title_prefixes",
                )
            )
            if "ignore_title_prefixes" in exclusions_raw
            else defaults.exclusions.ignore_title_prefixes
        ),
    )

    duplicate_label = str(comments_raw.get("duplicate_label", defaults.comments.duplicate_label)).strip()
    if not duplicate_label or len(duplicate_label) > 50:
        raise DuplixConfigError("comments.duplicate_label must be between 1 and 50 characters.")

    label_color = str(comments_raw.get("label_color", defaults.comments.label_color)).strip().lstrip("#")
    if len(label_color) != 6 or any(ch not in "0123456789abcdefABCDEF" for ch in label_color):
        raise DuplixConfigError("comments.label_color must be a 6-digit hex color.")

    comments = CommentConfig(
        duplicate_label=duplicate_label,
        label_color=label_color.lower(),
        label_description=str(
            comments_raw.get("label_description", defaults.comments.label_description)
        ).strip()[:100],
        update_existing=bool(comments_raw.get("update_existing", defaults.comments.update_existing)),
        remove_label_when_unmatched=bool(
            comments_raw.get(
                "remove_label_when_unmatched",
                defaults.comments.remove_label_when_unmatched,
            )
        ),
        retract_comment_when_unmatched=bool(
            comments_raw.get(
                "retract_comment_when_unmatched",
                defaults.comments.retract_comment_when_unmatched,
            )
        ),
        include_candidate_titles=bool(
            comments_raw.get("include_candidate_titles", defaults.comments.include_candidate_titles)
        ),
        max_comments_per_run=(
            _positive_int(
                comments_raw["max_comments_per_run"],
                "comments.max_comments_per_run",
                minimum=1,
                maximum=100,
            )
            if "max_comments_per_run" in comments_raw
            else defaults.comments.max_comments_per_run
        ),
        dry_run=bool(comments_raw.get("dry_run", defaults.comments.dry_run)),
        header_text=str(comments_raw.get("header_text", defaults.comments.header_text)).strip(),
        footer_text=str(comments_raw.get("footer_text", defaults.comments.footer_text)).strip(),
        retracted_text=str(comments_raw.get("retracted_text", defaults.comments.retracted_text)).strip(),
    )

    extra_ignored = (
        frozenset(_string_list(templates_raw["extra_ignored_sections"], "templates.extra_ignored_sections"))
        if "extra_ignored_sections" in templates_raw
        else frozenset()
    )
    ignored_sections = (
        frozenset(_string_list(templates_raw["ignored_sections"], "templates.ignored_sections"))
        if "ignored_sections" in templates_raw
        else (defaults.templates.ignored_sections | extra_ignored)
    )
    extra_boilerplate = (
        tuple(_string_list(templates_raw["extra_boilerplate_phrases"], "templates.extra_boilerplate_phrases"))
        if "extra_boilerplate_phrases" in templates_raw
        else ()
    )
    boilerplate_phrases = (
        tuple(_string_list(templates_raw["boilerplate_phrases"], "templates.boilerplate_phrases"))
        if "boilerplate_phrases" in templates_raw
        else (*defaults.templates.boilerplate_phrases, *extra_boilerplate)
    )
    raw_synonyms = _expect_mapping(templates_raw.get("custom_synonyms"), "templates.custom_synonyms")
    custom_synonyms = {
        str(k).strip().casefold(): str(v).strip().casefold()
        for k, v in raw_synonyms.items()
        if str(k).strip() and str(v).strip()
    }

    templates = TemplateConfig(
        ignored_sections=ignored_sections,
        log_section_prefixes=(
            tuple(
                _string_list(
                    templates_raw["log_section_prefixes"],
                    "templates.log_section_prefixes",
                )
            )
            if "log_section_prefixes" in templates_raw
            else defaults.templates.log_section_prefixes
        ),
        boilerplate_phrases=boilerplate_phrases,
        app_package_prefixes=(
            tuple(
                _string_list(
                    templates_raw["app_package_prefixes"],
                    "templates.app_package_prefixes",
                    lower=False,
                )
            )
            if "app_package_prefixes" in templates_raw
            else defaults.templates.app_package_prefixes
        ),
        custom_synonyms=custom_synonyms,
    )

    security = SecurityConfig(
        allowed_api_hosts=(
            frozenset(_string_list(security_raw["allowed_api_hosts"], "security.allowed_api_hosts"))
            if "allowed_api_hosts" in security_raw
            else defaults.security.allowed_api_hosts
        ),
        max_title_chars=(
            _positive_int(
                security_raw["max_title_chars"],
                "security.max_title_chars",
                minimum=64,
                maximum=4096,
            )
            if "max_title_chars" in security_raw
            else defaults.security.max_title_chars
        ),
        max_body_chars=(
            _positive_int(
                security_raw["max_body_chars"],
                "security.max_body_chars",
                minimum=1024,
                maximum=1_048_576,
            )
            if "max_body_chars" in security_raw
            else defaults.security.max_body_chars
        ),
        trusted_bot_logins=(
            frozenset(_string_list(security_raw["trusted_bot_logins"], "security.trusted_bot_logins"))
            if "trusted_bot_logins" in security_raw
            else defaults.security.trusted_bot_logins
        ),
    )

    cache = CacheConfig(
        enabled=bool(cache_raw.get("enabled", defaults.cache.enabled)),
        ttl_seconds=(
            _positive_int(
                cache_raw["ttl_seconds"],
                "cache.ttl_seconds",
                minimum=60,
                maximum=30 * 86400,
            )
            if "ttl_seconds" in cache_raw
            else defaults.cache.ttl_seconds
        ),
        max_entries=(
            _positive_int(
                cache_raw["max_entries"],
                "cache.max_entries",
                minimum=50,
                maximum=20000,
            )
            if "max_entries" in cache_raw
            else defaults.cache.max_entries
        ),
        max_bytes=(
            _positive_int(
                cache_raw["max_bytes"],
                "cache.max_bytes",
                minimum=65536,
                maximum=64 * 1024 * 1024,
            )
            if "max_bytes" in cache_raw
            else defaults.cache.max_bytes
        ),
    )

    return DuplixConfig(
        thresholds=thresholds,
        history=history,
        exclusions=exclusions,
        comments=comments,
        templates=templates,
        security=security,
        cache=cache,
    )


def apply_environment_overrides(
    config: DuplixConfig,
    environ: dict[str, str] | None = None,
) -> DuplixConfig:
    env = environ if environ is not None else dict(os.environ)
    updated = config

    raw_dry_run = env.get("DUPLIX_DRY_RUN", "").strip().casefold()
    if raw_dry_run in {"1", "true", "yes"}:
        updated = replace(updated, comments=replace(updated.comments, dry_run=True))
    elif raw_dry_run in {"0", "false", "no"}:
        updated = replace(updated, comments=replace(updated.comments, dry_run=False))

    raw_threshold = env.get("DUPLIX_COMMENT_THRESHOLD", "").strip()
    if raw_threshold:
        try:
            numeric = float(raw_threshold)
        except ValueError as exc:
            raise DuplixConfigError("DUPLIX_COMMENT_THRESHOLD must be a float.") from exc
        validated = _float_in_unit_interval(numeric, "DUPLIX_COMMENT_THRESHOLD")
        related = min(updated.thresholds.related_confidence, validated)
        updated = replace(
            updated,
            thresholds=replace(
                updated.thresholds,
                comment_confidence=validated,
                related_confidence=related,
            ),
        )

    raw_closed_days = env.get("DUPLIX_CLOSED_DAYS", "").strip()
    if raw_closed_days:
        try:
            days = int(raw_closed_days)
        except ValueError as exc:
            raise DuplixConfigError("DUPLIX_CLOSED_DAYS must be an integer.") from exc
        validated_days = _positive_int(days, "DUPLIX_CLOSED_DAYS", minimum=1, maximum=3650)
        updated = replace(
            updated,
            history=replace(updated.history, closed_lookback_days=validated_days),
        )

    return updated


def load_config(
    path: str | Path | None = None,
    *,
    environ: dict[str, str] | None = None,
) -> DuplixConfig:
    if path is None:
        config = DuplixConfig()
        return apply_environment_overrides(config, environ)

    config_path = Path(path)
    if not config_path.is_file():
        raise DuplixConfigError(f"Configuration file not found: {config_path}")

    raw_text = config_path.read_text(encoding="utf-8")
    suffix = config_path.suffix.casefold()
    try:
        parsed = json.loads(raw_text) if suffix == ".json" else tomllib.loads(raw_text)
    except (json.JSONDecodeError, tomllib.TOMLDecodeError) as exc:
        raise DuplixConfigError(f"Failed to parse {config_path}: {exc}") from exc

    if not isinstance(parsed, dict):
        raise DuplixConfigError(f"Configuration root in {config_path} must be an object/table.")

    return apply_environment_overrides(parse_config_mapping(parsed), environ)
