/**
 * KAIRO Firestore Security Rules Test Blueprint (Phase 0)
 * Documents the expected ALLOW / DENY invariants verified against firestore.rules.
 * Can be executed with @firebase/rules-unit-testing against a local Firestore emulator.
 */

export interface SecurityTestCase {
  id: string;
  description: string;
  actor: 'unauthenticated' | 'unverified_owner' | 'verified_owner' | 'other_verified_user';
  operation: 'get' | 'list' | 'create' | 'update' | 'delete';
  path: string;
  expected: 'ALLOW' | 'DENY';
}

export const KAIRO_SECURITY_TEST_CASES: SecurityTestCase[] = [
  {
    id: 'unauth-read-workspace',
    description: 'Blocks unauthenticated read of workspace root document',
    actor: 'unauthenticated',
    operation: 'get',
    path: '/users/enzo_uid',
    expected: 'DENY',
  },
  {
    id: 'unverified-email-write',
    description: 'Blocks authenticated user with email_verified == false',
    actor: 'unverified_owner',
    operation: 'create',
    path: '/users/enzo_uid/tasks/task-1',
    expected: 'DENY',
  },
  {
    id: 'cross-user-read-tasks',
    description: 'Blocks another verified user from reading owner tasks',
    actor: 'other_verified_user',
    operation: 'list',
    path: '/users/enzo_uid/tasks',
    expected: 'DENY',
  },
  {
    id: 'cross-user-delete-transaction',
    description: 'Blocks another verified user from deleting owner transactions',
    actor: 'other_verified_user',
    operation: 'delete',
    path: '/users/enzo_uid/transactions/tx-1',
    expected: 'DENY',
  },
  {
    id: 'owner-create-valid-workspace',
    description: 'Allows verified owner to create valid workspace with server timestamps',
    actor: 'verified_owner',
    operation: 'create',
    path: '/users/enzo_uid',
    expected: 'ALLOW',
  },
  {
    id: 'owner-mass-assignment-role',
    description: 'Blocks owner from injecting extra keys such as role/isAdmin on workspace',
    actor: 'verified_owner',
    operation: 'create',
    path: '/users/enzo_uid',
    expected: 'DENY',
  },
  {
    id: 'owner-forged-timestamp',
    description: 'Blocks owner from writing client-forged createdAt != request.time',
    actor: 'verified_owner',
    operation: 'create',
    path: '/users/enzo_uid/tasks/task-2',
    expected: 'DENY',
  },
  {
    id: 'owner-mutate-ownerId',
    description: 'Blocks owner from mutating immutable ownerId or createdAt during update',
    actor: 'verified_owner',
    operation: 'update',
    path: '/users/enzo_uid/tasks/task-1',
    expected: 'DENY',
  },
  {
    id: 'owner-oversized-cover-url',
    description: 'Blocks base64 data URI bomb in Event.coverUrl exceeding 500 chars',
    actor: 'verified_owner',
    operation: 'create',
    path: '/users/enzo_uid/events/evt-1',
    expected: 'DENY',
  },
  {
    id: 'owner-negative-transaction-amount',
    description: 'Blocks negative transaction amount or invalid transaction type enum',
    actor: 'verified_owner',
    operation: 'create',
    path: '/users/enzo_uid/transactions/tx-2',
    expected: 'DENY',
  },
  {
    id: 'owner-valid-task-update',
    description: 'Allows verified owner to update allowed task fields with updatedAt == request.time',
    actor: 'verified_owner',
    operation: 'update',
    path: '/users/enzo_uid/tasks/task-1',
    expected: 'ALLOW',
  },
  {
    id: 'owner-valid-delete',
    description: 'Allows verified owner to delete their own task document',
    actor: 'verified_owner',
    operation: 'delete',
    path: '/users/enzo_uid/tasks/task-1',
    expected: 'ALLOW',
  },
];
