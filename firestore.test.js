const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_001";
const ADMIN_EMAIL = "baziiiii8898@gmail.com";
const READER_UID = "reader_002";
const OTHER_UID = "reader_003";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function adminContext(emailVerified = true) {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: emailVerified,
  });
}

test("Unauthenticated users cannot read or write bot_posts, bot_meta, or bookmarks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("bot_posts").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("bot_meta").doc("main").get());
  await assertFails(unauthDb.collection("users").doc(READER_UID).collection("bookmarks").get());
  await assertFails(
    unauthDb.collection("bot_posts").doc("msg_1_1").set({
      visibility: "public",
      baleUpdateId: 1,
      baleMessageId: 1,
      baleChatId: 100,
      baleDateEpoch: 1700000000,
      authorUid: ADMIN_UID,
      senderName: "Bot",
      mediaType: "TEXT",
      text: "Hello",
      pinned: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Email spoofing with unverified admin email is rejected", async () => {
  const spoofDb = adminContext(false).firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(
    spoofDb.collection("bot_posts").doc("msg_100_1").set({
      visibility: "public",
      baleUpdateId: 1,
      baleMessageId: 1,
      baleChatId: 100,
      baleDateEpoch: 1700000000,
      authorUid: ADMIN_UID,
      senderName: "Spoof",
      mediaType: "TEXT",
      text: "Spoofed",
      pinned: false,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Verified admin can sync bot_meta and bot_posts; non-admin readers can read filtered public posts but cannot write/delete", async () => {
  const adminDb = adminContext(true).firestore();
  const readerDb = testEnv.authenticatedContext(READER_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    adminDb.collection("bot_meta").doc("main").set({
      visibility: "public",
      botId: 987654,
      botName: "ربات اطلاع‌رسانی",
      botUsername: "my_bale_bot",
      totalPosts: 1,
      updatedByUid: ADMIN_UID,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    adminDb.collection("bot_posts").doc("msg_100_10").set({
      visibility: "public",
      baleUpdateId: 42,
      baleMessageId: 10,
      baleChatId: 100,
      baleDateEpoch: 1700000000,
      authorUid: ADMIN_UID,
      senderName: "کانال خبری بله",
      mediaType: "PHOTO",
      text: "اطلاعیه مهم امروز",
      mediaFileId: "file_abc",
      mediaFilePath: "photos/file_1.jpg",
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Admin can pin/unpin post (partial update)
  await assertSucceeds(
    adminDb.collection("bot_posts").doc("msg_100_10").update({
      pinned: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reader can read bot_meta and filtered bot_posts query
  await assertSucceeds(readerDb.collection("bot_meta").doc("main").get());
  await assertSucceeds(
    readerDb.collection("bot_posts").where("visibility", "==", "public").get()
  );

  // Unfiltered list query on bot_posts is rejected
  await assertFails(readerDb.collection("bot_posts").get());

  // Reader cannot create, update, or delete bot_posts
  await assertFails(
    readerDb.collection("bot_posts").doc("msg_100_11").set({
      visibility: "public",
      baleUpdateId: 43,
      baleMessageId: 11,
      baleChatId: 100,
      baleDateEpoch: 1700000000,
      authorUid: READER_UID,
      senderName: "Hijack",
      mediaType: "TEXT",
      text: "Fake",
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    readerDb.collection("bot_posts").doc("msg_100_10").update({
      pinned: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(readerDb.collection("bot_posts").doc("msg_100_10").delete());

  // Reject ghost field & future timestamp & @DocumentId 'id' key
  await assertFails(
    adminDb.collection("bot_posts").doc("msg_100_12").set({
      id: "msg_100_12",
      visibility: "public",
      baleUpdateId: 44,
      baleMessageId: 12,
      baleChatId: 100,
      baleDateEpoch: 1700000000,
      authorUid: ADMIN_UID,
      senderName: "Bot",
      mediaType: "TEXT",
      text: "Invalid id field",
      pinned: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    adminDb.collection("bot_posts").doc("msg_100_13").set({
      visibility: "public",
      baleUpdateId: 45,
      baleMessageId: 13,
      baleChatId: 100,
      baleDateEpoch: 1700000000,
      authorUid: ADMIN_UID,
      senderName: "Bot",
      mediaType: "TEXT",
      text: "Future timestamp",
      pinned: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("User bookmarks are isolated per userId", async () => {
  const readerDb = testEnv.authenticatedContext(READER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    readerDb
      .collection("users")
      .doc(READER_UID)
      .collection("bookmarks")
      .doc("msg_100_10")
      .set({
        postId: "msg_100_10",
        senderName: "کانال خبری بله",
        mediaType: "TEXT",
        text: "اطلاعیه مهم",
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    readerDb.collection("users").doc(READER_UID).collection("bookmarks").get()
  );

  // Cross-user access fails
  await assertFails(
    otherDb.collection("users").doc(READER_UID).collection("bookmarks").get()
  );
  await assertFails(
    otherDb
      .collection("users")
      .doc(READER_UID)
      .collection("bookmarks")
      .doc("msg_100_10")
      .delete()
  );
});
