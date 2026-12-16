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
The native project foundation is committed. Secure authentication, institution-aware data access and real workflows follow in the next milestones. Compilation is not claimed until CI reports a successful build.
