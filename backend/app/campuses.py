from __future__ import annotations

from typing import Dict, List

DEFAULT_AUMS_URL = (
    "https://aumscn.amrita.edu/cas/login?service="
    "https%3A%2F%2Faumscn.amrita.edu%2Faums%2FJsp%2FCore_Common%2Findex.jsp"
)

CAMPUS_ORDER: List[str] = [
    "Amritapuri",
    "Bengaluru",
    "Coimbatore",
    "Kochi",
    "Chennai",
    "ASAS Kochi",
    "B Schools",
    "Mysuru",
    "Amaravati",
]

CAMPUS_LOGIN_URLS: Dict[str, str] = {
    "Amritapuri": (
        "https://aumsam.amrita.edu/cas/login?service="
        "https%3A%2F%2Faumsam.amrita.edu%2Faums%2FJsp%2FCore_Common%2Findex.jsp"
    ),
    "Bengaluru": (
        "https://aumsblr.amrita.edu/cas/login?service="
        "https%3A%2F%2Faumsblr.amrita.edu%2Faums%2FJsp%2FCore_Common%2Findex.jsp"
    ),
    "Coimbatore": (
        "https://aumscb.amrita.edu/cas/login?service="
        "https%3A%2F%2Faumscb.amrita.edu%2Faums%2FJsp%2FCore_Common%2Findex.jsp"
    ),
    "Kochi": (
        "https://aumsaims.amrita.edu/cas/login?service="
        "https%3A%2F%2Faumsaims.amrita.edu%2Faums%2FJsp%2FCore_Common%2Findex.jsp"
    ),
    "Chennai": DEFAULT_AUMS_URL,
    "ASAS Kochi": DEFAULT_AUMS_URL,
    "B Schools": DEFAULT_AUMS_URL,
    "Mysuru": DEFAULT_AUMS_URL,
    "Amaravati": DEFAULT_AUMS_URL,
}


def resolve_campus_url(campus: str | None, portal_url: str | None) -> tuple[str, str]:
    """Resolves the exact Amrita AUMS CAS login URL from the selected campus."""
    if campus:
        clean = campus.strip()
        for known_name, known_url in CAMPUS_LOGIN_URLS.items():
            if known_name.lower() == clean.lower():
                return known_name, known_url
    if portal_url and portal_url.strip().startswith("https://"):
        url = portal_url.strip()
        for known_name, known_url in CAMPUS_LOGIN_URLS.items():
            if known_url == url:
                return known_name, url
        return (campus or "Amrita AUMS"), url
    return "Chennai", DEFAULT_AUMS_URL
