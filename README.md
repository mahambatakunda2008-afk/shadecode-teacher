# Shadecode Teacher

A dedicated native Android client for the Shadecode school platform.

## Responsibility
Teacher workspace: assigned classes, learner lists, individual learner conversations, academic feedback, announcements, attendance, assignments, assessments and results.

## Shared foundation
- Existing Supabase project: zczdtffwzkctkxwmvalb.
- Shared records: institutions, memberships, groups, announcements and teacher-learner conversations.
- Shadecode Student remains a separate learner application.
- Database RLS and validated RPCs enforce access. Client-side role checks are never the security boundary.
- SCS is the shared communication capability, not a fourth client or duplicate database.

## Security
Never commit service-role keys, secret API keys, FCM service accounts, signing keys or private credentials. Supply the Supabase publishable key through SUPABASE_PUBLISHABLE_KEY.

## Build
Open the android directory in Android Studio, or run gradle :app:assembleDebug from that directory. Java 17 and Gradle 8.13 are used.

## Status

Secure sign-in and encrypted Android session persistence are implemented. The app discovers active school memberships and only exposes the teacher/tutor entry point. Class, learner, messaging and attendance workflows are the next milestone.

The native foundation is committed. Android CI is responsible for build verification; no successful compile is claimed until the workflow completes.
