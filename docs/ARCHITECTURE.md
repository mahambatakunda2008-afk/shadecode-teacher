# Shadecode Teacher architecture

## Product boundary
This client is for teachers and tutors. It does not create institutions, administer staff permissions or replace the learner application.

## System boundaries
- This repository owns its UI, navigation, local state and release lifecycle.
- Shadecode Student remains separate.
- Both school clients use the existing shared Supabase project and canonical institutional records.
- SCS is shared communication capability, not a fourth client or duplicate database.

## Security model
1. Supabase Auth establishes identity.
2. The database verifies active institution membership and role.
3. Row Level Security limits records to authorised institutions and participants.
4. Sensitive writes use validated RPCs where available.
5. Never trust client-supplied role names, user IDs or institution IDs as proof of permission.
6. Never ship a service-role or secret API key in an app.

## Platform strategy
- Native Android is the first delivery target.
- Keep presentation, domain and data layers separated so desktop support can be added without rewriting business rules.
- Core workflows must not depend on Vercel or a hosted web runtime.
- Screens should be compact, low-data and usable on modest devices.

## Shared data contracts
Existing tables include platform_institutions, platform_institution_members, platform_groups, platform_group_members, school_announcements, school_announcement_recipients, teacher_learner_conversations and teacher_learner_messages.

Announcement publishing uses publish_school_announcement. Teacher-to-learner messaging uses start_teacher_learner_conversation, reply_teacher_learner_conversation and mark_teacher_learner_messages_read. The clients must use the actual RPC signatures and server-side authorization rules.

## Milestones
1. Native project foundation and CI.
2. Supabase Auth, secure session persistence and institution discovery.
3. Role-checked navigation and institution/class selection.
4. Core product workflows.
5. Notifications, offline-safe drafts and sync.
6. Automated tests, release packaging and device verification.
