# KAIRO Firestore Security Specification

## 1. Access Model & Data Invariants
- **Strict Single-Owner Isolation:** Every collection lives under `/users/{userId}` and belongs exclusively to the authenticated user whose `request.auth.uid == userId` AND `request.auth.token.email_verified == true`.
- **No Unauthenticated Access:** Default catch-all rule denies every unmatched path (`allow read, write: if false;`). Unauthenticated users never read or write Firestore.
- **No Cross-User Access:** User A cannot `get`, `list`, `create`, `update`, or `delete` any document under `/users/{userB}` or any subcollection under `/users/{userB}/...`.
- **Immutable Identity & Audit Timestamps:**
  - `ownerId` must equal `userId` and `request.auth.uid` on creation and cannot be modified on update.
  - `createdAt` must equal `request.time` on creation and cannot be modified on update.
  - `updatedAt` must equal `request.time` on both creation and update.
- **Strict Payload Validation & Bounds:**
  - Every document ID matches `^[a-zA-Z0-9_-]{1,128}$`.
  - Every collection enforces exact required keys (`hasAll`) and no extra keys (`hasOnly`) on create, and explicit `affectedKeys().hasOnly(...)` on update.
  - Every string and array enforces explicit `.size()` ceilings to prevent storage bloat and 1 MB document abuse (no base64 data URLs allowed in `coverUrl`).
  - Enum fields (`status`, `priority`, `accent`, `category`, `type`, `source`, `stage`) are restricted to exact whitelists.
  - Numeric bounds prevent absurd or NaN values (`xp >= 0`, `progress` 0..100, `amount >= 0`, `estimatedCost >= 0`, `xpReward` 0..500).
- **Safe List Queries:** Every `allow list` verifies `isVerifiedOwner(userId)` AND `resource.data.ownerId == request.auth.uid`.

## 2. Adversarial Test Matrix ("Dirty Dozen")
1. **Unauthenticated Read/Write:** Anonymous request attempting `get` or `create` on `/users/uid1/tasks/task-1` -> **DENIED**.
2. **Unverified Email:** Authenticated user with `email_verified: false` attempting `create` on `/users/uid1` -> **DENIED**.
3. **Cross-Tenant Read (IDOR):** User `uid2` attempting `get` or `list` on `/users/uid1/transactions` -> **DENIED**.
4. **Cross-Tenant Write / Ownership Hijack:** User `uid1` creating `/users/uid1/tasks/t1` with `ownerId: "uid2"` -> **DENIED**.
5. **Immutable Field Tampering:** User `uid1` updating `/users/uid1/tasks/t1` to change `ownerId` or backdate `createdAt` -> **DENIED**.
6. **Client-Forged Timestamp:** User `uid1` creating `/users/uid1/tasks/t1` with client clock timestamp instead of `serverTimestamp()` (`request.time`) -> **DENIED**.
7. **Mass Assignment / Extra Key Injection:** User `uid1` creating `/users/uid1` with injected `"isAdmin": true` or `"role": "superadmin"` -> **DENIED**.
8. **Type Confusion:** User `uid1` setting `xp: "99999"` (string instead of number) or `amount: -500` on a transaction -> **DENIED**.
9. **Enum Bypass:** User `uid1` creating a task with `status: "archived"` or `priority: "critical"` outside allowed enums -> **DENIED**.
10. **Oversized String / Storage Bomb:** User `uid1` uploading a 500 KB base64 `data:image/...` string in `Event.coverUrl` (> 500 chars) or > 4000 chars in `Task.originalContext` -> **DENIED**.
11. **Oversized Array Bomb:** User `uid1` submitting 500 subtasks in `Task.subtasks` (> 40 items) or 5000 dates in `Habit.completedDates` (> 366 items) -> **DENIED**.
12. **Malformed Document ID:** User `uid1` writing to `/users/uid1/tasks/..bad$id` -> **DENIED**.
