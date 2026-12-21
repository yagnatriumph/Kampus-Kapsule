# Kampus Kapsule Backend (Portal Sync API)

FastAPI backend that authenticates with your campus web portal, holds a server-side session token, and returns structured attendance & internal marks JSON for the **Kampus Kapsule** Android app.

> **Security note:** Plaintext passwords are never saved to disk or logged. The Android app stores your session token and (only if "Keep me logged in" is enabled) your portal credentials encrypted with **Android Keystore AES-256-GCM**. Portals guarded by CAPTCHA/2FA return `403 CAPTCHA_REQUIRED` so the user can sign in directly via browser instead of bypassing verification.

## Quick Start (Local)

```bash
cd backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
```

- Android Emulator reaches your Mac's localhost at **`http://10.0.2.2:8000/`**.
- Default mode is `PORTAL_MODE=demo`, which simulates real login, persistent sessions, and live attendance/marks updates on every refresh.

## Connecting Your Real Campus Portal

Create `backend/.env`:

```env
PORTAL_MODE=html
PORTAL_BASE_URL=https://portal.yourcollege.edu
PORTAL_LOGIN_PATH=/login
PORTAL_ATTENDANCE_PATH=/attendance
PORTAL_MARKS_PATH=/marks
PORTAL_USERNAME_FIELD=username
PORTAL_PASSWORD_FIELD=password
```

Then adjust the CSS selectors in `app/scrapers/generic_html.py` (`_parse_subjects`, `_parse_attendance`, `_parse_marks`) to match your college portal's HTML tables.
