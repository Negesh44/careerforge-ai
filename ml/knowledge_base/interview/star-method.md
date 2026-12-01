# The STAR Method for Interview Storytelling

## What Is STAR?

The **STAR** framework keeps behavioral and project answers structured, concise, and concrete instead of rambling:

- **S — Situation (15%):** Briefly establish context—the project, team size, timeline, or technical setting.
- **T — Task (15%):** State your specific goal, constraint, or ownership responsibility.
- **A — Action (50%):** Walk through the concrete steps *you* took (architectural decisions, debugging techniques, collaboration, code/test changes). Use "I" for your own actions, even in team settings.
- **R — Result (20%):** Share the verifiable outcome—reliability gained, test pass verification, latency/workflow improvement, or lesson applied going forward.

## Example Application (Technical Debugging)

- *Situation:* During our placement tracker project integration, frontend API calls broke intermittently when backend validation returned structured errors.
- *Task:* I needed to make API error handling consistent and prevent silent UI crashes.
- *Action:* I standardized Spring Boot `@RestControllerAdvice` error payloads (`message`, `fieldErrors`), updated Axios error extraction, and added WebMvc tests for invalid inputs.
- *Result:* All validation failures displayed clear user messages and automated controller tests verified every error branch.
