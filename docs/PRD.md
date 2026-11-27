# CampusBrain
## Product Requirements Document (PRD)

**Product:** CampusBrain  
**Tagline:** Your college life, understood.  
**Version:** 1.0  
**Status:** Hackathon MVP specification  
**Target platform:** Responsive web application  
**Primary interface:** Streamlit  
**Primary language:** Python  
**Storage philosophy:** Local-first  
**AI integration:** Gemma 4 API  
**Voice integration:** ElevenLabs API  
**Potential integration:** Gmail API (read-only, user-authorized)

---

## 1. Product Overview

CampusBrain is an AI-powered academic productivity assistant that transforms college documents, notices, timetables, syllabi, and academic emails into searchable knowledge, actionable tasks, reminders, and personalized academic plans.

Students frequently receive academic information across PDFs, email notifications, Google Classroom announcements, and other channels. Important deadlines can be buried in long notices or forgotten among everyday messages.

CampusBrain consolidates this information into one personal academic workspace.

Users can upload documents, ask questions about their contents, extract and confirm deadlines, track attendance, create study plans, and receive concise academic briefings.

The application uses Gemma 4 for language understanding and reasoning, while deterministic application logic handles calculations, persistence, and task scheduling. ElevenLabs provides optional spoken summaries.

The application stores documents and academic records locally by default. AI API requests transmit only the information necessary for the requested operation, subject to the selected provider's terms and the application's privacy controls.

## 2. Problem Statement

Students face five recurring problems:

1. Academic information is scattered across documents, emails, and announcements.
2. Important dates and submission deadlines are easy to miss.
3. Finding specific information in long PDFs is time-consuming.
4. Attendance tracking requires repetitive manual calculations.
5. Creating a realistic study plan from a syllabus and exam schedule is difficult.

CampusBrain addresses these problems by converting unstructured academic information into a searchable, organized, and actionable personal knowledge base.

## 3. Product Vision

Build a personal academic operating system that helps students answer three questions:

- What do I need to know?
- What do I need to do?
- What should I work on next?

The long-term vision is to reduce academic information overload without requiring students to abandon their existing tools.

## 4. Target Users

### Primary user: University student

A student who receives academic notices, assignments, timetables, syllabi, and examination schedules and wants a single place to organize them.

### Secondary user: Student preparing for examinations

A student who needs syllabus-based revision plans, deadline tracking, and subject-wise attendance calculations.

### Future user: Student using Google Classroom

A student who wants academic emails and Classroom-related notifications imported and organized automatically.

## 5. Product Principles

- **Local-first:** Original documents and academic records remain on the user's device by default.
- **Source-backed AI:** Answers should reference the documents or messages supporting them.
- **User-confirmed actions:** AI-extracted deadlines must be reviewed before becoming confirmed tasks.
- **Privacy by design:** Request minimal permissions and avoid unnecessary transmission of personal data.
- **Practical over flashy:** Every feature should solve a recognizable student problem.
- **Explainable calculations:** Attendance percentages and projections must be calculated using application logic, not guessed by an LLM.
- **Modular architecture:** New integrations should not require rewriting the entire application.

## 6. Core Features and Requirements

### 6.1 Academic Inbox and Document Management

**Purpose:** Provide a central place for academic documents and imported information.

Functional requirements:

- Allow users to upload supported PDF documents.
- Support document categories such as timetables, academic calendars, notices, syllabi, assignments, and examination information.
- Extract document text while preserving page references.
- Store original files locally.
- Maintain document metadata, including title, category, import date, and processing status.
- Detect duplicate imports where practical.
- Allow users to view, remove, and reprocess documents.
- Display clear errors for unsupported, scanned, or unreadable files.

Scanned PDFs may require OCR. OCR is an enhancement, not a prerequisite for the initial MVP.

### 6.2 Academic Knowledge and Chat

**Purpose:** Allow students to query their own academic information.

Functional requirements:

- Accept natural-language questions.
- Retrieve relevant passages from imported documents.
- Provide answers grounded in retrieved information.
- Display source document names and page numbers.
- Clearly indicate when available information is insufficient.
- Support document summaries and syllabus explanations.
- Support commands such as creating a task or drafting a study plan.
- Separate generated suggestions from confirmed academic facts.

Example queries:

- "When is my next internal examination?"
- "Summarize the important dates in this notice."
- "Explain the syllabus for this subject."
- "Create a revision plan for the next seven days."
- "What deadlines do I have this week?"

### 6.3 Deadline Extraction and Planner

**Purpose:** Turn academic information into actionable tasks.

Functional requirements:

- Identify candidate deadlines in documents and, later, imported emails.
- Extract the date, description, source, and confidence or review status.
- Ask users to confirm ambiguous dates.
- Store confirmed tasks in a local database.
- Support task creation, editing, completion, and deletion.
- Display upcoming deadlines in chronological order.
- Allow users to set reminder preferences.
- Detect potential duplicate tasks originating from different sources.

Dates must retain their source and original wording where possible. Ambiguous dates, missing years, and conflicting notices must not be silently resolved by the model.

For the MVP, reminders can appear inside the application. Background notifications require a separately implemented scheduling mechanism.

### 6.4 Attendance Tracker

**Purpose:** Help students maintain subject-wise attendance records.

Functional requirements:

- Allow users to create subjects and enter attended or missed classes.
- Calculate attendance percentage for each subject.
- Allow a configurable attendance target.
- Estimate the number of additional classes needed to reach the target.
- Estimate the effect of attending or missing future classes.
- Show warning indicators when attendance approaches or falls below the target.
- Allow correction of incorrect records.

Calculation:

Attendance percentage = (Classes attended / Total classes held) × 100.

The calculation must be deterministic and tested. CampusBrain must not claim to have access to official college attendance records unless a verified integration is implemented.

### 6.5 Study Planner

**Purpose:** Convert academic goals and syllabus information into an editable study plan.

Functional requirements:

- Accept subject names, examination dates, available study hours, and syllabus topics.
- Generate a proposed revision schedule.
- Prioritize upcoming deadlines and examinations.
- Allow users to edit or remove generated sessions.
- Track task completion.
- Display the plan by day and subject.

The system should explain that generated plans are suggestions, not guarantees of academic performance.

### 6.6 Voice Briefings with ElevenLabs

**Purpose:** Make academic information easier to consume.

Functional requirements:

- Generate a concise summary of upcoming academic deadlines.
- Convert selected summaries into speech using ElevenLabs.
- Provide playback controls.
- Allow users to choose which information is sent to the voice provider.
- Handle API failures without breaking other application features.

Voice output must remain optional. Users should be able to use all core features without ElevenLabs.

### 6.7 Gmail Integration — Planned Extension

**Purpose:** Import relevant academic emails without requiring manual copying or uploading.

Functional requirements:

- Let users explicitly connect a Google account through OAuth.
- Request only the permissions needed for the selected functionality.
- Begin with read-only access.
- Search a limited set of potentially relevant messages.
- Identify academic notifications, assignments, deadlines, examination announcements, and relevant attachments.
- Extract useful information and preserve the originating message's reference.
- Let users review imported items before saving them as confirmed tasks.
- Prevent duplicate imports.
- Provide a disconnect option and a way to remove locally stored imported data.
- Display connection and synchronization status.

Gmail synchronization must be optional. The application must not request permission to send, modify, or delete emails for the initial feature.

Gmail API authorization, testing, and any applicable Google verification requirements must be addressed before distributing the integration publicly.

### 6.8 User Interface and Experience

The application should provide:

- A minimal, responsive interface.
- Dark and light themes.
- Clear navigation between Inbox, Chat, Planner, Attendance, and Settings.
- An at-a-glance dashboard.
- Consistent loading, success, empty, and error states.
- Readable source citations.
- A polished demonstration flow suitable for a live hackathon presentation.

The interface should prioritize clarity and fast interaction over excessive animations or decorative elements.

## 7. AI and Data Architecture

### AI responsibilities

Gemma 4 is responsible for:

- Summarizing academic documents.
- Answering questions using retrieved context.
- Identifying candidate deadlines and tasks.
- Explaining syllabus topics.
- Drafting study plans and briefings.

### Application responsibilities

The application is responsible for:

- File storage and database operations.
- Text extraction and retrieval.
- Source tracking.
- Date validation and task confirmation.
- Attendance calculations.
- Deduplication.
- Reminder scheduling and task status.
- Permission enforcement and error handling.

### Retrieval workflow

1. Ingest the document.
2. Extract text and page metadata.
3. Divide text into searchable chunks.
4. Store chunks and metadata locally.
5. Retrieve relevant chunks when the user asks a question.
6. Send only relevant context to Gemma 4.
7. Display the answer alongside source references.
8. Ask the user to confirm any proposed action.

For the initial MVP, SQLite and local files are sufficient. A local text-search index can be used before introducing a vector database.

### Suggested technology stack

- Python
- Streamlit
- SQLite
- PyMuPDF or an equivalent PDF extraction library
- A retrieval module with source and page metadata
- Gemma 4 through the event-approved API or runtime
- ElevenLabs API for optional speech output
- Gmail API and OAuth for a later integration
- Git and GitHub for version control

## 8. Data Model

The initial database should support the following entities:

**Documents**
- ID
- Title
- File path
- Category
- Import timestamp
- Processing status

**Document chunks**
- ID
- Document ID
- Page number
- Extracted text
- Search metadata

**Tasks**
- ID
- Title
- Description
- Due date
- Source reference
- Status
- Confirmation status
- Reminder preference

**Subjects**
- ID
- Subject name
- Attendance target

**Attendance records**
- ID
- Subject ID
- Class date
- Attendance status

**Imported messages**
- ID
- Provider message ID
- Sender
- Subject
- Received timestamp
- Relevant extracted content
- Processing status

Sensitive tokens and API credentials must not be stored in ordinary application tables or committed to source control.

## 9. Privacy and Security

- Keep uploaded documents and structured academic records local by default.
- Clearly disclose when text is sent to a hosted AI or voice API.
- Never commit API keys, OAuth tokens, personal documents, or student records to GitHub.
- Store OAuth credentials using an appropriate protected mechanism.
- Request only necessary Google permissions.
- Treat email and document contents as untrusted input.
- Prevent imported text from overriding system instructions or triggering unauthorized actions.
- Require explicit confirmation before creating consequential tasks from uncertain information.
- Provide document deletion and Gmail disconnection controls.
- Use synthetic or authorized data for demonstrations.
- Avoid storing full email bodies when the extracted information and source reference are sufficient.

## 10. MVP Scope

### Must have

- Functional Streamlit application.
- PDF upload and text extraction.
- Local document storage and metadata.
- Source-backed AI chat.
- Local task storage.
- Deadline extraction and confirmation.
- Basic attendance calculator.
- Clean dashboard and dark/light theme.
- Gemma 4 integration.
- Public GitHub repository with README and appropriate license.

### Should have

- Upcoming-deadline dashboard.
- Syllabus-based study plan.
- ElevenLabs spoken briefing.
- Improved duplicate detection.
- Sample-data demo mode.

### Could have

- Gmail import.
- OCR for scanned PDFs.
- Calendar export.
- Background notifications.
- Advanced semantic search.

### Out of scope for the initial hackathon

- Direct access to official university databases.
- Automatic changes to Google Classroom.
- Sending or deleting emails.
- Complex multi-user account management.
- Full mobile application.
- Guaranteed autonomous extraction of every academic deadline.

## 11. Success Metrics

The MVP is successful when:

1. A user can upload and query a supported PDF.
2. Answers identify relevant source pages.
3. Unsupported questions are handled without fabricated facts.
4. Extracted deadlines can be reviewed and saved locally.
5. Attendance calculations pass basic test cases.
6. The application runs reliably on the developer's laptop.
7. The live demonstration can be completed using prepared sample documents.
8. The repository includes setup instructions and a working project description.
9. AI and voice integrations fail gracefully when unavailable.

## 12. Hackathon Demonstration Plan

**Target demo duration: 2–3 minutes.**

1. Upload a sample academic notice.
2. Ask CampusBrain to summarize the important information.
3. Ask a question and show the cited source page.
4. Extract a deadline and confirm it as a task.
5. Display the task on the academic dashboard.
6. Demonstrate the attendance calculator.
7. Play a short ElevenLabs briefing if the integration is stable.

Gmail can be demonstrated using live OAuth integration if it is ready and authorized. Otherwise, show a clearly labelled sample-email import flow.

## 13. Development Milestones

**Milestone 1 — Foundation**
Project structure, environment, database, navigation, and document upload.

**Milestone 2 — Knowledge**
Text extraction, local storage, retrieval, and source-backed chat.

**Milestone 3 — Academic actions**
Deadline confirmation, task dashboard, and attendance calculations.

**Milestone 4 — Presentation**
Dark/light theme, polished UI, sample data, error handling, and demo rehearsal.

**Milestone 5 — Integrations**
Gemma 4 reliability improvements, ElevenLabs, and optional Gmail support.

## 14. Risks and Mitigations

**Hallucinated academic information:** Require source-backed answers and explicit uncertainty.

**Ambiguous dates:** Preserve original wording and ask for confirmation.

**API downtime or quota limits:** Provide error states and prepare a demo fallback.

**Overly ambitious scope:** Complete the document-to-answer-to-task workflow before optional features.

**OAuth delays:** Keep Gmail integration modular and use sample data when necessary.

**Privacy concerns:** Minimize permissions and disclose all external data transfers.

**Time constraints:** Prioritize a working end-to-end demonstration over feature count.

## 15. Definition of Done

CampusBrain is ready for its initial hackathon demonstration when a user can upload a college PDF, ask a question about it, receive a source-backed answer, confirm a deadline, view that task in the planner, and calculate attendance without losing data between application interactions.

Gemma 4 must be meaningfully integrated, and the ElevenLabs feature should be demonstrated if stable. Gmail remains optional for the first release.

**Product principle:** CampusBrain should help students act on reliable academic information—not merely generate convincing text.