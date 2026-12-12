#!/usr/bin/env bash
# سكربت اختياري لرفع المشروع إلى GitHub بأمر واحد (للمستخدمين على Linux / macOS).
# الاستخدام:  ./push_to_github.sh https://github.com/<اسمك>/<المستودع>.git
# سيطلب منك Git اسم المستخدم و "Personal Access Token" كلمةً للمرور.
# ملاحظة أمان: ملف .gitignore يمنع رفع أي ملف مفتاح (‎.keystore / .jks‎) تلقائياً.
# Usage:  ./push_to_github.sh https://github.com/<user>/<repo>.git
# (git will ask for your GitHub username + a Personal Access Token as the password)
set -e
REPO_URL="${1:?Usage: ./push_to_github.sh https://github.com/<user>/<repo>.git}"
[ -d .git ] || git init
git checkout -B main
git add -A
git commit -m "Future Steps – Android 6+ build-ready (Codemagic)" || true
git remote remove origin 2>/dev/null || true
git remote add origin "$REPO_URL"
git push -u origin main
