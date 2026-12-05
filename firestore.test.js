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
  await assertFails(unauthDb.collection("reels").get());
  await assertFails(unauthDb.collection("follows").get());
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

  // Partial update preserving createdAt and userId (including realName, avatarBase64, bannerKey, bannerBase64, favoriteFriendUids)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice W.",
      realName: "Alice Liddell",
      avatarBase64: "ZmFrZV9hdmF0YXJfanBlZw==",
      bannerKey: "custom",
      bannerBase64: "ZmFrZV9iYW5uZXJfanBlZw==",
      favoriteFriendUids: [BOB_UID],
      snapScore: 15,
      updatedAt: pastTime(500),
    })
  );

  // Invalid bannerKey must fail
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bannerKey: "invalid_theme",
      updatedAt: pastTime(450),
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
  // Bob cannot spoof or delete Alice's handle
  await assertFails(
    bobDb.collection("usernames").doc("alice_snap").update({
      displayName: "Spoof",
      updatedAt: pastTime(500),
    })
  );
  await assertFails(bobDb.collection("usernames").doc("alice_snap").delete());

  // Alice can migrate to a new @username handle and delete her old handle
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_flash").set({
      userId: ALICE_UID,
      username: "alice_flash",
      displayName: "Alice",
      avatarColor: 2,
      createdAt: pastTime(300),
      updatedAt: pastTime(300),
    })
  );
  await assertSucceeds(aliceDb.collection("usernames").doc("alice_snap").delete());
});

test("Friendships enforce memberUids, recipient-only accept, and scoped queries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastTime(5000);
  const friendshipId = `${ALICE_UID}_${BOB_UID}`;

  // Existence check before creating friendship must succeed
  const preCheck = await assertSucceeds(aliceDb.collection("friendships").doc(friendshipId).get());
  if (preCheck.exists) throw new Error("Expected non-existent doc");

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

  // Bob (recipient) can accept and check conversation existence before creating chat
  await assertSucceeds(
    bobDb.collection("friendships").doc(friendshipId).update({
      status: "accepted",
      updatedAt: pastTime(500),
    })
  );
  const convId = `chat_${ALICE_UID}_${BOB_UID}`;
  await assertSucceeds(bobDb.collection("conversations").doc(convId).get());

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

  // Send video message with framesBase64 and update chat wallpaper
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_3").set({
      conversationId: convId,
      senderId: ALICE_UID,
      senderName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "video",
      text: "Check out this clip!",
      imageBase64: "ZmFrZV92aWRlb19jb3Zlcg==",
      framesBase64: ["ZmFrZV92aWRlb19jb3Zlcg=="],
      filterName: "normal",
      durationSeconds: 5,
      savedInChat: false,
      viewedByUids: [],
      expired: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reply to a chat message with reply metadata
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_4").set({
      conversationId: convId,
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "text",
      text: "Love that clip!",
      durationSeconds: 0,
      savedInChat: false,
      viewedByUids: [],
      expired: false,
      replyToMessageId: "msg_3",
      replyToSenderName: "Alice",
      replyToPreviewText: "Check out this clip!",
      createdAt: pastTime(250),
      updatedAt: pastTime(250),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_bad_reply").set({
      conversationId: convId,
      senderId: BOB_UID,
      senderName: "Bob",
      memberUids: [ALICE_UID, BOB_UID],
      messageType: "text",
      text: "Too long reply preview",
      durationSeconds: 0,
      savedInChat: false,
      viewedByUids: [],
      expired: false,
      replyToMessageId: "msg_3",
      replyToSenderName: "Alice",
      replyToPreviewText: "X".repeat(205),
      createdAt: pastTime(240),
      updatedAt: pastTime(240),
    })
  );

  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).update({
      wallpaperKey: "ocean",
      wallpaperBase64: "",
      updatedAt: pastTime(200),
    })
  );

  await assertFails(
    bobDb.collection("conversations").doc(convId).update({
      wallpaperKey: "invalid_key",
      wallpaperBase64: "",
      updatedAt: pastTime(150),
    })
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).update({
      wallpaperKey: "sunset",
      wallpaperBase64: "",
      updatedAt: pastTime(150),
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
      songId: "neon_pulse",
      songTitle: "Neon Pulse",
      songArtist: "DJ Nova",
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

test("Reels allow signed-in feed reads, author-only create/delete, and consistent like updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("reels").doc("reel_1").set({
      authorId: ALICE_UID,
      authorUsername: "alice_snap",
      authorDisplayName: "Alice",
      authorAvatarColor: 1,
      caption: "Night drive",
      imageBase64: "ZmFrZV9yZWVsX2pwZWc=",
      framesBase64: ["ZmFrZV9yZWVsX2pwZWc="],
      mediaKind: "video",
      filterName: "sunset",
      durationSeconds: 6,
      songId: "midnight_drive",
      songTitle: "Midnight Drive",
      songArtist: "Kairo",
      likedByUids: [],
      likeCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Signed-in users can list and read reels
  await assertSucceeds(bobDb.collection("reels").get());

  // Bob can like Alice's reel with matching likeCount
  await assertSucceeds(
    bobDb.collection("reels").doc("reel_1").update({
      likedByUids: [BOB_UID],
      likeCount: 1,
      updatedAt: pastTime(500),
    })
  );

  // Bob cannot spoof mismatched likeCount or delete Alice's reel
  await assertFails(
    bobDb.collection("reels").doc("reel_1").update({
      likedByUids: [BOB_UID],
      likeCount: 99,
      updatedAt: pastTime(400),
    })
  );

  // Bob can comment on Alice's reel, reply to a comment, and increment commentCount
  await assertSucceeds(
    bobDb.collection("reels").doc("reel_1").collection("comments").doc("c_1").set({
      reelId: "reel_1",
      authorId: BOB_UID,
      authorUsername: "bob_snap",
      authorDisplayName: "Bob",
      authorAvatarColor: 2,
      text: "So cool!",
      createdAt: pastTime(300),
      updatedAt: pastTime(300),
    })
  );
  await assertSucceeds(
    aliceDb.collection("reels").doc("reel_1").collection("comments").doc("c_2").set({
      reelId: "reel_1",
      authorId: ALICE_UID,
      authorUsername: "alice_snap",
      authorDisplayName: "Alice",
      authorAvatarColor: 1,
      text: "Thank you!",
      replyToCommentId: "c_1",
      replyToUsername: "bob_snap",
      replyToText: "So cool!",
      createdAt: pastTime(250),
      updatedAt: pastTime(250),
    })
  );
  await assertFails(
    aliceDb.collection("reels").doc("reel_1").collection("comments").doc("c_bad").set({
      reelId: "reel_1",
      authorId: ALICE_UID,
      authorUsername: "alice_snap",
      authorDisplayName: "Alice",
      authorAvatarColor: 1,
      text: "Bad reply",
      replyToCommentId: "c_1",
      replyToUsername: "bob_snap",
      replyToText: "Y".repeat(205),
      createdAt: pastTime(240),
      updatedAt: pastTime(240),
    })
  );
  await assertSucceeds(
    bobDb.collection("reels").doc("reel_1").update({
      commentCount: 1,
      updatedAt: pastTime(200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("reels").doc("reel_1").collection("comments").get()
  );
  // Alice cannot delete Bob's comment; Bob can delete his own comment
  await assertFails(
    aliceDb.collection("reels").doc("reel_1").collection("comments").doc("c_1").delete()
  );
  await assertSucceeds(
    bobDb.collection("reels").doc("reel_1").collection("comments").doc("c_1").delete()
  );

  await assertFails(bobDb.collection("reels").doc("reel_1").delete());
  await assertSucceeds(aliceDb.collection("reels").doc("reel_1").delete());
});

test("Follows allow follower-scoped create, read, and unfollow", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const followId = `${BOB_UID}_${ALICE_UID}`;
  const ts = pastTime(5000);

  await assertSucceeds(bobDb.collection("follows").doc(followId).get());
  await assertSucceeds(
    bobDb.collection("follows").doc(followId).set({
      followerId: BOB_UID,
      followedId: ALICE_UID,
      followerUsername: "bob_snap",
      followedUsername: "alice_snap",
      followedDisplayName: "Alice",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    bobDb.collection("follows").where("followerId", "==", BOB_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("follows").where("followedId", "==", ALICE_UID).get()
  );
  await assertFails(charlieDb.collection("follows").doc(followId).get());
  await assertFails(aliceDb.collection("follows").doc(followId).delete());
  await assertSucceeds(bobDb.collection("follows").doc(followId).delete());
});

test("Calls enforce caller/callee membership, ringing-to-active transitions, and side-isolated media updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const callId = "call_1";
  const ts = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).set({
      memberUids: [ALICE_UID, BOB_UID],
      callerId: ALICE_UID,
      callerName: "Alice",
      callerAvatarColor: 1,
      calleeId: BOB_UID,
      calleeName: "Bob",
      calleeAvatarColor: 2,
      callType: "video",
      status: "ringing",
      callerMicEnabled: true,
      callerCameraEnabled: true,
      calleeMicEnabled: true,
      calleeCameraEnabled: true,
      callerAudioSeq: 0,
      calleeAudioSeq: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Scoped list query succeeds; unfiltered query and third-party read fail
  await assertSucceeds(
    bobDb.collection("calls").where("memberUids", "array-contains", BOB_UID).get()
  );
  await assertFails(bobDb.collection("calls").get());
  await assertFails(charlieDb.collection("calls").doc(callId).get());

  // Caller cannot force call into active state
  await assertFails(
    aliceDb.collection("calls").doc(callId).update({
      status: "active",
      updatedAt: pastTime(400),
    })
  );

  // Callee can answer call and stream callee media fields
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).update({
      status: "active",
      calleeCameraEnabled: true,
      calleeFrameBase64: "ZmFrZV9jYWxsX2ZyYW1l",
      calleeAudioBase64: "ZmFrZV9hdWRpbw==",
      calleeAudioSeq: 1,
      updatedAt: pastTime(300),
    })
  );

  // Caller cannot overwrite callee's video frame, but can update caller's frame and end call
  await assertFails(
    aliceDb.collection("calls").doc(callId).update({
      calleeFrameBase64: "aGFja2Vk",
      updatedAt: pastTime(200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).update({
      callerFrameBase64: "YWxpY2VfZnJhbWU=",
      callerAudioBase64: "YWxpY2VfYXVkaW8=",
      callerAudioSeq: 1,
      updatedAt: pastTime(150),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).update({
      status: "ended",
      updatedAt: pastTime(100),
    })
  );
});

test("Locations enforce friend-scoped viewerUids, valid coordinates, and Ghost Mode delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastTime(5000);

  // Unauthenticated / unfiltered list denied
  await assertFails(bobDb.collection("locations").get());

  // Alice reveals her location only to herself and Bob
  await assertSucceeds(
    aliceDb.collection("locations").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "alice_snap",
      displayName: "Alice",
      avatarColor: 1,
      latitude: 37.7749,
      longitude: -122.4194,
      cityLabel: "San Francisco",
      moodStatus: "Chilling",
      viewerUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can read and query scoped locations; Charlie is blocked
  await assertSucceeds(bobDb.collection("locations").doc(ALICE_UID).get());
  await assertSucceeds(
    bobDb.collection("locations").where("viewerUids", "array-contains", BOB_UID).get()
  );
  await assertFails(charlieDb.collection("locations").doc(ALICE_UID).get());

  // Bob cannot overwrite Alice's location or spoof another uid
  await assertFails(
    bobDb.collection("locations").doc(ALICE_UID).update({
      moodStatus: "Hacked",
      updatedAt: pastTime(200),
    })
  );
  await assertFails(
    bobDb.collection("locations").doc(ALICE_UID).set({
      userId: ALICE_UID,
      username: "bob_snap",
      displayName: "Bob",
      avatarColor: 2,
      latitude: 10.0,
      longitude: 10.0,
      viewerUids: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Out-of-range latitude must fail
  await assertFails(
    aliceDb.collection("locations").doc(ALICE_UID).update({
      latitude: 120.0,
      updatedAt: pastTime(150),
    })
  );

  // Alice updates coordinates & mood status
  await assertSucceeds(
    aliceDb.collection("locations").doc(ALICE_UID).update({
      latitude: 37.781,
      longitude: -122.409,
      moodStatus: "Coffee",
      updatedAt: pastTime(100),
    })
  );

  // Ghost Mode: Alice deletes her location doc; Bob can no longer overwrite/delete it
  await assertFails(bobDb.collection("locations").doc(ALICE_UID).delete());
  await assertSucceeds(aliceDb.collection("locations").doc(ALICE_UID).delete());
});

