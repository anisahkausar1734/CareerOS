# CareerOS — Local Career Mentor

Frontend-only incremental patch after Internship Analyzer. It restores Anisah's original 378-line Mentor page: purple hero, six original suggested question tiles, left/right chat bubbles, scrollable conversation, and single-line Send/Enter input. The visible name is Career Mentor because the restored feature uses deterministic local guidance rather than a generative AI service.

## Windows
Apply the previous patches in order through InternshipAnalyzer. At CareerOS repository root after downloading:
```powershell
$patch = "$env:USERPROFILE\Downloads\CareerOS-CareerMentor-incremental.patch"
git apply --check $patch
# Only after a successful check:
git apply $patch
```
Frontend terminal:
```powershell
npm run build
node --test tests/*.test.js
npm run dev
```
No backend source, database, API configuration or restart is needed for this patch. Keep the previous verified backend running.

## Smoke test
Open Career Mentor from the sidebar / Dashboard search. The previous /ai-mentor route still works. Select a tile; the prompt is filled and only sent when you click Send or press Enter. The original suggestions remain:
- 🎯 How to improve ATS Score → current resume checklist advice (not an ATS score); preparation link.
- 📄 Review My Resume → local current document signals.
- 💼 Internship Tips → real private tracker counts, manual opportunity search and Internship Analyzer link.
- 🎤 Speaking Skills → current-role interview practice plus a general speaking exercise you can do privately.
- 🚀 Projects to build → suggestions from your current reviewed role rubric and actual private portfolio counts.
- 🧠 Skill Gap Analysis → current declared skill coverage and priority practice terms.

Test a fictional account with a profile and resume, then change the profile role or a milestone and ask again. Ask an unsupported question like “What is the capital of France?”; the mentor explains its limited scope. Enter a general speaking/communication practice question to see the same supported interview-practice topic. No audio upload or speech evaluation occurs. Messages are current-tab-only and each question is independent. Clear conversation or navigate away to discard. The Career Copilot button opens the existing separate Copilot page, not another service.

## Implementation and privacy
The old AICareerMentor page called external /api/gemini/ask directly; it remains gated. The restored page sends only a bounded question (1–500 characters) to existing session-scoped /api/copilot/me POST, protected by the verified session/CSRF interceptor. Original suggestion prompts are mapped to reviewed local questions explicitly; other supported questions go through the same existing topic classifier. The speaking-practice exercise is a static, general local suggestion, not an evaluation of abilities. The backend remains account-scoped, reading only relevant local account evidence with no external AI, provider credentials, profile changes, auto search/application, or recruiter prediction. Only reviewed internal action links are exposed. No history, account ID or email is sent; at most 40 transient message bubbles in browser memory, no localStorage. Navigating away cancels the client request. Errors are shown clearly without invented advice.

## Verification
Vite production build (2,308 modules) and all 23 frontend Node tests passed, including two new mentor tests for prompt mapping, bounds, reviewed navigation and truthful speaking exercise/error handling. Apply and reverse checks passed against the exact InternshipAnalyzer baseline. No backend code changed; the verified 36-test synthetic backend suite remains the baseline. Windows staging visual smoke test remains.
