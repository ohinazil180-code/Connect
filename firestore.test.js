const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const CHARLIE_UID = "charlie_uid_3";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("userDirectory").where("discoverable", "==", true).get());
  await assertFails(unauthDb.collection("chats").where("participants", "array-contains", ALICE_UID).get());
  await assertFails(unauthDb.collection("calls").where("participants", "array-contains", ALICE_UID).get());
});

test("Users PII isolation and directory discovery parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Alice creates private profile
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      name: "Alice Rahman",
      username: "alice_r",
      bio: "Hello!",
      online: true,
      lastSeen: now,
      privacy: { lastSeen: "everyone", photo: "everyone", about: "everyone", addToGroups: "everyone", readReceipts: true, onlineStatus: true, whoCanCall: "everyone" },
      blocked: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice's private PII doc
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Shadow update with ghost field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice creates public non-PII directory entry
  await assertSucceeds(
    aliceDb.collection("userDirectory").doc(ALICE_UID).set({
      uid: ALICE_UID,
      name: "Alice Rahman",
      nameLower: "alice rahman",
      username: "alice_r",
      online: true,
      discoverable: true,
      lastSeen: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob can query discoverable directory entries, but unfiltered query fails
  await assertSucceeds(bobDb.collection("userDirectory").where("discoverable", "==", true).get());
  await assertFails(bobDb.collection("userDirectory").get());
});

test("Chats, messages, reactions, 60m delete-for-everyone, and participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_ab").set({
      type: "direct",
      participants: [ALICE_UID, BOB_UID],
      admins: [ALICE_UID],
      createdBy: ALICE_UID,
      inviteEnabled: false,
      editInfoMode: "admins",
      sendMessagesMode: "everyone",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Authenticated user can check whether deterministic DM chat exists when missing
  await assertSucceeds(aliceDb.collection("chats").doc("dm_missing_check").get());

  // Non-participant Charlie cannot read chat or list unfiltered chats
  await assertFails(charlieDb.collection("chats").doc("chat_ab").get());
  await assertFails(charlieDb.collection("chats").get());
  await assertSucceeds(bobDb.collection("chats").where("participants", "array-contains", BOB_UID).get());

  // Alice sends a message
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").set({
      senderId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      type: "text",
      text: "Hey Bob!",
      forwarded: false,
      edited: false,
      deletedForAll: false,
      reactions: {},
      deliveredTo: [],
      readBy: [],
      deletedFor: [],
      starredBy: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Charlie cannot read messages or query unfiltered / Bob's messages; Bob can query his messages
  await assertFails(charlieDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").get());
  await assertFails(charlieDb.collection("chats").doc("chat_ab").collection("messages").get());
  await assertFails(charlieDb.collection("chats").doc("chat_ab").collection("messages").where("memberUids", "array-contains", BOB_UID).get());
  await assertSucceeds(bobDb.collection("chats").doc("chat_ab").collection("messages").where("memberUids", "array-contains", BOB_UID).get());

  // Bob reacts and marks read
  await assertSucceeds(
    bobDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").update({
      reactions: { [BOB_UID]: "👍" },
      readBy: [BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot edit Alice's message text or delete for everyone
  await assertFails(
    bobDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").update({
      text: "Hacked",
      edited: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").update({
      deletedForAll: true,
      text: "This message was deleted",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice deletes her own message for everyone within 60m
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_ab").collection("messages").doc("msg_1").update({
      deletedForAll: true,
      text: "This message was deleted",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Calls ledger, terminal state locking, and per-user call history", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_ab").set({
      type: "direct",
      participants: [ALICE_UID, BOB_UID],
      admins: [ALICE_UID],
      createdBy: ALICE_UID,
      inviteEnabled: false,
      editInfoMode: "admins",
      sendMessagesMode: "everyone",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      chatId: "chat_ab",
      callType: "video",
      groupCall: false,
      initiatorId: ALICE_UID,
      participants: [ALICE_UID, BOB_UID],
      status: "ringing",
      durationSec: 0,
      startedAt: now,
      updatedAt: now,
    })
  );

  // Authenticated user can check missing call doc, but Charlie cannot read existing call
  await assertSucceeds(aliceDb.collection("calls").doc("call_missing_check").get());
  await assertFails(charlieDb.collection("calls").doc("call_1").get());

  // Bob answers call -> active -> ended
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "active",
      answeredAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ended",
      endedAt: new Date(Date.now() - 500),
      durationSec: 12,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state locking: cannot modify after ended
  await assertFails(
    bobDb.collection("calls").doc("call_1").update({
      status: "active",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Per-user call history isolation
  await assertSucceeds(
    aliceDb.collection("callHistory").doc(ALICE_UID).collection("entries").doc("call_1").set({
      callId: "call_1",
      chatId: "chat_ab",
      peerUid: BOB_UID,
      peerName: "Bob",
      direction: "outgoing",
      callType: "video",
      groupCall: false,
      durationSec: 12,
      hidden: false,
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("callHistory").doc(ALICE_UID).collection("entries").get());
});

test("Cross-device media chunks, WebRTC signals, and userAvatars participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_media").set({
      type: "direct",
      participants: [ALICE_UID, BOB_UID],
      admins: [ALICE_UID],
      createdBy: ALICE_UID,
      inviteEnabled: false,
      editInfoMode: "admins",
      sendMessagesMode: "everyone",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice uploads media chunk; Bob reads; Charlie denied
  await assertSucceeds(
    aliceDb.collection("chats").doc("chat_media").collection("mediaChunks").doc("m1_0").set({
      senderId: ALICE_UID,
      mediaId: "m1",
      index: 0,
      totalChunks: 1,
      dataBase64: "SGVsbG8=",
      mimeType: "image/jpeg",
      fileName: "photo.jpg",
      sizeBytes: 5,
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("chats").doc("chat_media").collection("mediaChunks").where("mediaId", "==", "m1").get());
  await assertFails(charlieDb.collection("chats").doc("chat_media").collection("mediaChunks").doc("m1_0").get());

  // Call and WebRTC signals isolation
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_vid_1").set({
      chatId: "chat_media",
      callType: "video",
      groupCall: false,
      initiatorId: ALICE_UID,
      participants: [ALICE_UID, BOB_UID],
      status: "ringing",
      durationSec: 0,
      startedAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_vid_1").collection("signals").doc("sig_1").set({
      senderId: ALICE_UID,
      targetId: BOB_UID,
      kind: "offer",
      sdp: "v=0...",
      sdpType: "offer",
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("calls").doc("call_vid_1").collection("signals").get());
  await assertFails(charlieDb.collection("calls").doc("call_vid_1").collection("signals").get());

  // User avatar ownership
  await assertSucceeds(
    aliceDb.collection("userAvatars").doc(ALICE_UID).set({
      uid: ALICE_UID,
      dataBase64: "AQID",
      mimeType: "image/jpeg",
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("userAvatars").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("userAvatars").doc(ALICE_UID).set({
    uid: ALICE_UID,
    dataBase64: "AQID",
    mimeType: "image/jpeg",
    updatedAt: now,
  }));
});
