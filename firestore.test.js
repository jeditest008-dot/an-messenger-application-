const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(ms = 1000) {
  return new Date(Date.now() - ms);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any FlashChat collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("usernames").doc("alice_1").get());
  await assertFails(unauthDb.collection("friendships").get());
  await assertFails(unauthDb.collection("conversations").get());
  await assertFails(unauthDb.collection("stories").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_1",
      displayName: "Alice",
      avatarColor: 1,
      snapScore: 0,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    })
  );
});

test("Users collection isolates private PII and allows owner CRUD", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_snap",
      displayName: "Alice",
      realName: "Alice Wonderland",
      email: "alice@example.com",
      avatarColor: 2,
      snapScore: 10,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Partial update preserving createdAt and userId (including realName & avatarBase64)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice W.",
      realName: "Alice Liddell",
      avatarBase64: "ZmFrZV9hdmF0YXJfanBlZw==",
      snapScore: 15,
      updatedAt: pastTime(500),
    })
  );

  // Oversized realName (> 60 chars) must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      realName: "A".repeat(65),
      updatedAt: pastTime(400),
    })
  );

  // Bob cannot read Alice's private user doc (PII isolation) or update it
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastTime(500),
    })
  );

  // Reject ghost field / @DocumentId id injection / future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      id: BOB_UID,
      userId: BOB_UID,
      username: "bob_snap",
      displayName: "Bob",
      avatarColor: 1,
      snapScore: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      username: "bob_snap",
      displayName: "Bob",
      avatarColor: 1,
      snapScore: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: ts,
    })
  );
});

test("Usernames lookup allows exact get by signed-in user, denies list scraping and spoofing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_snap").set({
      userId: ALICE_UID,
      username: "alice_snap",
      displayName: "Alice",
      avatarColor: 2,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Exact lookup succeeds
  await assertSucceeds(bobDb.collection("usernames").doc("alice_snap").get());
  // Blanket list scraping fails
  await assertFails(bobDb.collection("usernames").get());
  // Bob cannot spoof Alice's handle
  await assertFails(
    bobDb.collection("usernames").doc("alice_snap").update({
      displayName: "Spoof",
      updatedAt: pastTime(500),
    })
  );
});

test("Friendships enforce memberUids, recipient-only accept, and scoped queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastTime(5000);
  const friendshipId = `${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("friendships").doc(friendshipId).set({
      memberUids: [ALICE_UID, BOB_UID],
      requesterId: ALICE_UID,
      recipientId: BOB_UID,
      requesterUsername: "alice_snap",
      requesterDisplayName: "Alice",
      requesterAvatarColor: 1,
      recipientUsername: "bob_snap",
      recipientDisplayName: "Bob",
      recipientAvatarColor: 2,
      status: "pending",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice (requester) cannot accept her own request
  await assertFails(
    aliceDb.collection("friendships").doc(friendshipId).update({
      status: "accepted",
      updatedAt: pastTime(500),
    })
  );

  // Bob (recipient) can accept
  await assertSucceeds(
    bobDb.collection("friendships").doc(friendshipId).update({
      status: "accepted",
      updatedAt: pastTime(500),
    })
  );

  // Scoped list query succeeds; unfiltered query or Charlie's read fails
  await assertSucceeds(
    aliceDb.collection("friendships").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("friendships").get());
  await assertFails(charlieDb.collection("friendships").doc(friendshipId).get());
});

test("Conversations and ephemeral SnapMessages enforce membership, query alignment, and expiry updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastTime(5000);
  const convId = `chat_${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      memberUids: [ALICE_UID, BOB_UID],
      creatorId: ALICE_UID,
      peerId: BOB_UID,
      creatorName: "Alice",
      peerName: "Bob",
      creatorAvatarColor: 1,
      peerAvatarColor: 2,
      lastMessageText: "Sent a Snap",
      lastMessageType: "snap",
      lastSenderId: ALICE_UID,
      hasUnreadSnapFor: BOB_UID,
      hasUnreadChatFor: "",
      streakCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Scoped conversation list succeeds; unfiltered fails
  await assertSucceeds(
    bobDb.collection("conversations").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("conversations").get());
  await assertFails(charlieDb.collection("conversations").doc(convId).get());

  // Send photo snap message (matches Kotlin map without optional null keys)
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "snap",
      text: "Hey Bob!",
      imageBase64: "ZmFrZV9iYXNlNjRfanBlZw==",
      filterName: "sunset",
      durationSeconds: 5,
      savedInChat: false,
      viewedByUids: [],
      expired: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Send text message omitting optional imageBase64 and filterName
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_2").set({
      conversationId: convId,
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "text",
      text: "Got your snap!",
      durationSeconds: 0,
      savedInChat: false,
      viewedByUids: [],
      expired: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Scoped message list succeeds; unfiltered message list fails; Charlie denied
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages")
      .where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").get()
  );

  // Bob marks snap viewed & expired (clears imageBase64)
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      viewedByUids: [BOB_UID],
      expired: true,
      imageBase64: "",
      updatedAt: pastTime(500),
    })
  );

  // Alice toggles savedInChat on text message
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_2").update({
      savedInChat: true,
      updatedAt: pastTime(400),
    })
  );

  // Reject mutating message text or senderId on update
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_2").update({
      text: "Edited",
      updatedAt: pastTime(300),
    })
  );
});

test("Stories enforce viewerUids scoping, seenByUids updates, and author-only delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      authorId: ALICE_UID,
      authorUsername: "alice_snap",
      authorDisplayName: "Alice",
      authorAvatarColor: 1,
      viewerUids: [ALICE_UID, BOB_UID],
      seenByUids: [],
      caption: "Midnight coffee",
      imageBase64: "ZmFrZV9zdG9yeV9qcGVn",
      filterName: "cyan",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can query stories containing his UID and mark as seen
  await assertSucceeds(
    bobDb.collection("stories").where("viewerUids", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("stories").doc("story_1").update({
      seenByUids: [BOB_UID],
      updatedAt: pastTime(500),
    })
  );

  // Unfiltered query & non-viewer Charlie fail
  await assertFails(bobDb.collection("stories").get());
  await assertFails(charlieDb.collection("stories").doc("story_1").get());
  await assertFails(bobDb.collection("stories").doc("story_1").delete());
  await assertSucceeds(aliceDb.collection("stories").doc("story_1").delete());
});
