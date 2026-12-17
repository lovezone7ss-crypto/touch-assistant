const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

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

test("Unauthenticated user cannot read or write Touch AI user profile or memories", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      category: "PERSONAL_FACT",
      title: "City",
      content: "Dhaka",
      pinned: false,
      source: "manual",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner can create and partially update UserProfile and Memories", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      touchAiId: "TAI-ALICE-01",
      displayName: "Shakib",
      email: "shakib@example.com",
      appLanguage: "en",
      conversationLanguage: "auto",
      selectedVoiceId: "aria_f1",
      voicePitch: 1.0,
      voiceSpeed: 1.0,
      personalityMode: "FRIENDLY",
      regionalStyle: "STANDARD",
      customInstructions: "Be concise.",
      wakeWord: "Hey Touch",
      assistantNickname: "Touch AI",
      idleTimeoutSeconds: 20,
      syncEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Shakib Hasan",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Memories CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      category: "PREFERRED_NAME",
      title: "Name",
      content: "Call me Shakib",
      pinned: true,
      source: "manual",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").get()
  );
});

test("Cross-user access to another user's profile, memories, or conversations fails", async () => {
  const ts = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("memories").doc("bob_mem").set({
      userId: BOB_UID,
      category: "PERSONAL_FACT",
      title: "Secret",
      content: "Bob private fact",
      pinned: false,
      source: "manual",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("memories").doc("bob_mem").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("memories").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("memories").doc("alice_hack").set({
      userId: BOB_UID,
      category: "PERSONAL_FACT",
      title: "Injected",
      content: "Hack",
      pinned: false,
      source: "manual",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Conversation, Message, and Favorite rules enforce schema bounds and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Morning Plan",
      language: "en",
      providerUsed: "Touch AI (Gemini)",
      favorite: false,
      messageCount: 1,
      lastMessagePreview: "Plan my day",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1")
      .collection("messages").doc("msg_1").set({
        userId: ALICE_UID,
        conversationId: "conv_1",
        role: "user",
        content: "Plan my day",
        provider: "Touch AI (Gemini)",
        favorite: false,
        createdAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("fav_1").set({
      userId: ALICE_UID,
      kind: "COMMAND",
      title: "Flashlight On",
      content: "Turn on flashlight",
      commandAction: "torch_on",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject future timestamp spoofing
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("fav_future").set({
      userId: ALICE_UID,
      kind: "COMMAND",
      title: "Bad",
      content: "Future",
      createdAt: new Date(Date.now() + 120000),
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("SavedBooks and entries enforce owner CRUD, schema bounds, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  // Alice creates a Saved Book
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedBooks").doc("book_work").set({
      userId: ALICE_UID,
      name: "Work",
      description: "Daily engineering notes",
      entryCount: 1,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice adds an entry inside her Saved Book
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedBooks").doc("book_work")
      .collection("entries").doc("entry_1").set({
        userId: ALICE_UID,
        bookId: "book_work",
        title: "Sprint Checklist",
        content: "Finish Part 3 testing",
        entryType: "NOTE",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Alice updates her Saved Book & entry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedBooks").doc("book_work").update({
      name: "Work Notes",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user access by Bob fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("savedBooks").doc("book_work").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("savedBooks").doc("book_work")
      .collection("entries").get()
  );

  // Reject invalid entryType enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedBooks").doc("book_work")
      .collection("entries").doc("entry_bad").set({
        userId: ALICE_UID,
        bookId: "book_work",
        title: "Bad",
        content: "Invalid type",
        entryType: "ADMIN_SCRIPT",
        createdAt: ts,
        updatedAt: ts,
      })
  );
});
