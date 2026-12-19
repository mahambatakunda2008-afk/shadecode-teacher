# Shadecode Teacher

A dedicated native Android client for the Shadecode school platform.

## Responsibility
Teacher workspace: assigned classes, learner lists, individual learner conversations, academic feedback, announcements, attendance, assignments, assessments and results as those workflows are implemented and verified.

## Shared foundation
- Existing Supabase project: zczdtffwzkctkxwmvalb.
- Shared records: institutions, memberships, groups, announcements and teacher-learner conversations.
- Shadecode Student remains a separate learner application.
- Database RLS and validated RPCs enforce access. Client-side role checks are never the security boundary.
- SCS is the shared communication capability, not a fourth client or duplicate database.
- The canonical SCS commercial-readiness and delivery plan is maintained in the [Shadecode Administration repository](https://github.com/mahambatakunda2008-afk/shadecode-administration/blob/main/docs/SCS_COMMERCIAL_READINESS_AND_MILESTONES.md).

## Security
Never commit service-role keys, secret API keys, FCM service accounts, signing keys or private credentials. Supply the Supabase publishable key through SUPABASE_PUBLISHABLE_KEY.

## Build
Open the android directory in Android Studio, or run gradle :app:assembleDebug from that directory. Java 17 and Gradle 8.13 are used.

## Status (2026-12-19)

The canonical SCS delivery plan and live technical audit are maintained in the [Administration repository](https://github.com/mahambatakunda2008-afk/shadecode-administration/blob/main/docs/SCS_COMMERCIAL_READINESS_AND_MILESTONES.md) and [technical audit](https://github.com/mahambatakunda2008-afk/shadecode-administration/blob/main/docs/SCS_TECHNICAL_AUDIT_2026-12-19.md). Teacher Android verification passed on 2026-12-19 with debug APK assembly and upload. This is build evidence, not end-to-end pilot readiness.

Implemented in the current source:
- Supabase sign-in/session foundation and assigned-group discovery.
- Authorised learner listing for assigned groups.
- Attendance loading, draft saving and publishing.
- School/class announcement loading and publishing.
- Teacher-to-individual-learner conversation creation, conversation listing and message retrieval/reply data operations.

Verification:
- Android CI has successful completed runs from 2026-12-16.
- Source presence is not proof of a complete live workflow. Real institution, teacher, learner and parent fixtures and end-to-end access/delivery tests remain outstanding.
- Remote FCM delivery remains gated until Firebase configuration and credentials are installed and verified.
- No production readiness or current device-install verification is claimed.

Next: verify the live RPC/RLS contracts with controlled synthetic accounts, then close parent-side visibility, notification and integration gaps.
