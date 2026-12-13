const test = require('node:test');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');
const firebase = require('firebase/compat/app');
require('firebase/compat/firestore');

const PROJECT_ID = 'gen-lang-client-0271903480';
const RULES = fs.readFileSync('firestore.rules', 'utf8');
const serverTimestamp = () => firebase.firestore.FieldValue.serverTimestamp();

let testEnv;

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: RULES,
      host: '127.0.0.1',
      port: 8080,
    },
  });
});

test.after(async () => {
  if (testEnv) await testEnv.cleanup();
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

function dbFor(uid) {
  return testEnv.authenticatedContext(uid).firestore();
}

function unauthDb() {
  return testEnv.unauthenticatedContext().firestore();
}

test('unauthenticated access is denied everywhere', async () => {
  const anon = unauthDb();
  await assertFails(anon.doc('handles/alice').get());
  await assertFails(anon.doc('users/alice_uid').get());
  await assertFails(anon.collection('circle_requests').get());
  await assertFails(anon.collection('conversations').get());
  await assertFails(anon.collection('posts').get());
});

test('handle directory allows exact get for signed-in users, denies listing, enforces owner writes', async () => {
  const alice = dbFor('alice_uid');
  const bob = dbFor('bob_uid');

  await assertSucceeds(
    alice.doc('handles/alice').set({
      uid: 'alice_uid',
      name: 'Alice',
      username: 'alice',
      avatarUrl: 'https://example.com/a.jpg',
      bio: 'Hello',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(bob.doc('handles/alice').get());
  await assertFails(bob.collection('handles').get());

  await assertFails(
    bob.doc('handles/alice').set({
      uid: 'bob_uid',
      name: 'Bob',
      username: 'alice',
      avatarUrl: '',
      bio: '',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );
});

test('user profile allows owner read/write, rejects >12 circle members and rejects non-owner writes', async () => {
  const alice = dbFor('alice_uid');
  const bob = dbFor('bob_uid');
  const charlie = dbFor('charlie_uid');

  await assertSucceeds(
    alice.doc('users/alice_uid').set({
      uid: 'alice_uid',
      name: 'Alice',
      username: 'alice',
      avatarUrl: 'https://example.com/a.jpg',
      bio: 'Film & tea',
      statusText: 'Listening',
      circleMemberUids: ['bob_uid'],
      streakCount: 5,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(bob.doc('users/alice_uid').get());
  await assertFails(charlie.doc('users/alice_uid').get());

  await assertFails(
    bob.doc('users/alice_uid').update({
      bio: 'Hacked',
      updatedAt: serverTimestamp(),
    })
  );

  const tooMany = Array.from({ length: 13 }, (_, i) => `u_${i}`);
  await assertFails(
    alice.doc('users/alice_uid').update({
      circleMemberUids: tooMany,
      updatedAt: serverTimestamp(),
    })
  );
});

test('circle requests: sender creates PENDING, recipient accepts, third-party denied', async () => {
  const alice = dbFor('alice_uid');
  const bob = dbFor('bob_uid');
  const charlie = dbFor('charlie_uid');

  await assertSucceeds(
    alice.doc('circle_requests/alice_uid__bob_uid').set({
      fromUid: 'alice_uid',
      fromName: 'Alice',
      fromUsername: 'alice',
      fromAvatarUrl: '',
      toUid: 'bob_uid',
      toName: 'Bob',
      toUsername: 'bob',
      toAvatarUrl: '',
      status: 'PENDING',
      note: 'Join my circle!',
      participantUids: ['alice_uid', 'bob_uid'],
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    bob.collection('circle_requests').where('participantUids', 'array-contains', 'bob_uid').get()
  );

  await assertFails(charlie.collection('circle_requests').get());

  await assertFails(
    charlie.doc('circle_requests/alice_uid__bob_uid').update({
      status: 'ACCEPTED',
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(
    alice.doc('circle_requests/alice_uid__bob_uid').update({
      status: 'ACCEPTED',
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    bob.doc('circle_requests/alice_uid__bob_uid').update({
      status: 'ACCEPTED',
      updatedAt: serverTimestamp(),
    })
  );
});

test('conversations and messages enforce memberUids parity and deny outsiders', async () => {
  const alice = dbFor('alice_uid');
  const bob = dbFor('bob_uid');
  const charlie = dbFor('charlie_uid');

  await assertSucceeds(
    alice.doc('conversations/conv_group_1').set({
      groupChat: true,
      groupName: 'Film Club',
      groupEmoji: '🎞️',
      creatorUid: 'alice_uid',
      memberUids: ['alice_uid', 'bob_uid'],
      memberNames: { alice_uid: 'Alice', bob_uid: 'Bob' },
      memberUsernames: { alice_uid: 'alice', bob_uid: 'bob' },
      memberAvatars: { alice_uid: '', bob_uid: '' },
      lastMessage: 'Created group',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    bob.collection('conversations').where('memberUids', 'array-contains', 'bob_uid').get()
  );

  await assertFails(charlie.doc('conversations/conv_group_1').get());

  await assertSucceeds(
    bob.doc('conversations/conv_group_1/messages/msg_1').set({
      senderUid: 'bob_uid',
      senderName: 'Bob',
      text: 'Hey Alice!',
      mediaUrl: '',
      voiceNote: false,
      voiceDurationSec: 0,
      memberUids: ['alice_uid', 'bob_uid'],
      createdAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    alice
      .collection('conversations/conv_group_1/messages')
      .where('memberUids', 'array-contains', 'alice_uid')
      .get()
  );

  await assertFails(
    charlie.doc('conversations/conv_group_1/messages/msg_2').set({
      senderUid: 'charlie_uid',
      senderName: 'Charlie',
      text: 'Intruder',
      mediaUrl: '',
      voiceNote: false,
      voiceDurationSec: 0,
      memberUids: ['alice_uid', 'bob_uid'],
      createdAt: serverTimestamp(),
    })
  );

  await assertFails(charlie.doc('conversations/conv_group_1/messages/msg_1').get());
  await assertFails(charlie.collection('conversations/conv_group_1/messages').get());
  const charlieSnap = await assertSucceeds(
    charlie
      .collection('conversations/conv_group_1/messages')
      .where('memberUids', 'array-contains', 'charlie_uid')
      .get()
  );
  if (!charlieSnap.empty) {
    throw new Error('Expected empty snapshot for outsider');
  }
});

test('posts and comments restrict visibility to visibleToUids and allow circle reactions', async () => {
  const alice = dbFor('alice_uid');
  const bob = dbFor('bob_uid');
  const charlie = dbFor('charlie_uid');

  await assertSucceeds(
    alice.doc('posts/post_1').set({
      authorUid: 'alice_uid',
      authorName: 'Alice',
      authorUsername: 'alice',
      authorAvatarUrl: '',
      type: 'THOUGHT',
      mediaUrl: '',
      thoughtText: 'Quiet Sunday morning.',
      thoughtGradientIndex: 1,
      filterName: 'Original',
      caption: '',
      location: 'Home',
      closeFriendsOnly: true,
      visibleToUids: ['alice_uid', 'bob_uid'],
      reactions: {},
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    bob.collection('posts').where('visibleToUids', 'array-contains', 'bob_uid').get()
  );

  await assertSucceeds(
    bob.doc('posts/post_1').update({
      reactions: { bob_uid: 'HEART' },
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    bob.doc('posts/post_1/comments/c_1').set({
      authorUid: 'bob_uid',
      authorName: 'Bob',
      authorUsername: 'bob',
      authorAvatarUrl: '',
      text: 'Love this!',
      visibleToUids: ['alice_uid', 'bob_uid'],
      createdAt: serverTimestamp(),
    })
  );

  await assertFails(charlie.doc('posts/post_1').get());
  await assertFails(
    charlie.doc('posts/post_1').update({
      reactions: { charlie_uid: 'FIRE' },
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(alice.doc('posts/post_1').delete());
});
