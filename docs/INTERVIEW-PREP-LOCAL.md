# CareerOS — Interview Prep

Frontend-only incremental patch after CareerMentor. The original simple role input (default Backend Developer), Beginner/Intermediate/Advanced selector, Generate Questions and question panel are restored in the shared CareerOS sidebar/gradient visual style. The old external question generator and separate Mock Interview remain gated.

## Windows
Apply previous patches in order through Career Mentor. At the repo root after downloading:
```powershell
$patch = "$env:USERPROFILE\Downloads\CareerOS-InterviewPrep-incremental.patch"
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
No backend changes or restart are needed.

## Smoke test
Open **Interview Prep** in the sidebar; /interview-prep and old /interview-questions alias both work. Dashboard practice cards and Career Mentor also link to this page. Mock Interview (/interview) is still a separate gated feature, not silently renamed to the prep page.

Choose Backend Developer and Beginner; click Generate Questions. Answer aloud or on paper before clicking Show Hint or Reveal Answer Checkpoints. Click Another Practice Set to rotate through a finite curated bank. Individual hints/checkpoints start hidden again for each set. Some questions overlap across sets, and the bank cycles transparently. Change difficulty or role and generate; the content changes, not merely the label. Try AI Engineer Intern, Frontend Developer, Software Engineer, Data Analyst, Data Scientist, Full-stack Developer. An unsupported role such as an unreviewed cybersecurity role returns an explicit message without invented questions; select a supported role instead.

## Question content and safety
There are **72 unique authored questions**, 4 questions in each of 3 levels for 6 role families (backend, frontend, software engineering, AI/ML, data analyst, data scientist). The Full-stack Developer option blends two existing backend and two frontend questions per level, with the same role-specific evidence checkpoints. Three questions per practice set; cycling rotates all four reviewed questions for the chosen role/level. Common aliases map to curated roles, not arbitrary generated topics. Examples: beginner backend HTTP/REST, intermediate SQL/concurrency, advanced idempotent retries/outbox; frontend HTML/state/accessibility/rendering; software data structures/algorithms/reliability; ML leakage/calibration; data analysis joins/metric definitions/A-B tests; data science validation/causal inference/uncertainty. Hints and checkpoints encourage reasoning and technical explanation rather than rote scripted responses.

All questions and checkpoints are local code data, not actual company interview questions, generated answers, guaranteed interviews, or a hiring/competence assessment. No profile or actual student records are read, sent or modified. No answer recording, voice capture, grade, model call, network search, AI credits, provider data or paid services. Other reviewed pages remain unchanged. Current-session selection/hint visibility is not persisted.

## Validation
Vite production build succeeded (2,309 modules); all 26 frontend Node tests passed. The three new tests verify all role-level pairs, distinct authored cards, hints/checkpoint content, reachable bank rotation, aliases, role/difficulty differences and unsupported input rejection. Apply and reverse checks pass on the exact CareerMentor baseline. Backend code unchanged; previous 36-test synthetic backend suite remains the baseline. Windows visual smoke test remains.
