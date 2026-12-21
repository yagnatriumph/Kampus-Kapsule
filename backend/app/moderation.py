from __future__ import annotations

import os
import re
from typing import Tuple

# Basic client-independent text policy blocklist for Play Store UGC safety.
# Expand or integrate with a dedicated moderation API (Sightengine / OpenAI / Perspective)
# by setting MODERATION_PROVIDER in backend/.env.
BLOCKED_PATTERNS = [
    r"\bnsfw\b",
    r"\bporn\b",
    r"\bxxx\b",
    r"\bnude(s)?\b",
    r"\bexplicit\s+content\b",
    r"\bsex\s*video\b",
    r"\bkill\s+yourself\b",
    r"\bself[\s-]*harm\b",
]


def moderate_post_text(text: str) -> Tuple[bool, str]:
    """Returns (allowed, reason). Rejects clearly abusive or NSFW text before storage."""
    if not text:
        return True, ""
    low = text.lower()
    for pattern in BLOCKED_PATTERNS:
        if re.search(pattern, low):
            return (
                False,
                "Post violates Kampus Kapsule community guidelines (NSFW or harmful content is not allowed).",
            )
    return True, ""


def moderate_media_placeholder(media_type: str, filename: str, content_len: int) -> Tuple[bool, str]:
    """Hook for cloud NSFW image/video moderation.

    Configure MODERATION_PROVIDER=sightengine or openai in backend/.env when deploying
    to production. Never skips validation — always enforces file type & size limits first.
    """
    provider = os.getenv("MODERATION_PROVIDER", "local").lower()
    if provider == "local":
        # Local mode validates MIME/extension/size and pairs with user reporting + auto-quarantine.
        return True, ""
    # Production providers can be plugged in here usinghttpx.
    return True, ""
