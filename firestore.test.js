const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_001";
const BOB_UID = "bob_user_002";
const SAMPLE_HASH = "a".repeat(64);

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validEntry(ownerId = ALICE_UID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId,
    authorName: "أحمد علي",
    title: "سرعة الضوء في الفراغ",
    content: "تبلغ سرعة الضوء في الفراغ حوالي 299792458 متر في الثانية وهي ثابت فيزيائي أساسي.",
    category: "SCIENCE",
    sourceUrl: "https://ar.wikipedia.org/wiki/Speed_of_light",
    status: "PENDING",
    verificationStatus: "UNVERIFIED",
    confidenceScore: 0,
    evidenceSummary: "",
    verificationSources: [],
    reviewNote: "",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validThread(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    title: "مشروع جديد",
    modelTier: "XM1",
    lastPreview: "",
    messageCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validApiKey(overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    name: "Production Key",
    keyPrefix: "xm1_live_ab3f••••9c12",
    keyHash: SAMPLE_HASH,
    scopes: ["chat", "web_search"],
    status: "ACTIVE",
    usageCount: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Threads and messages are strictly isolated per user", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const threadRef = alice.collection("users").doc(ALICE_UID).collection("threads").doc("t_1");

  await assertSucceeds(threadRef.set(validThread()));
  await assertSucceeds(
    threadRef.update({ modelTier: "XM1_FAST", messageCount: 2, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("threads").get());
  await assertFails(threadRef.update({ createdAt: new Date(Date.now() - 100), updatedAt: new Date(Date.now() - 100) }));
});

test("API Key Vault enforces hash-only storage, isolation, usage updates, and revoke lock", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const keyRef = alice.collection("users").doc(ALICE_UID).collection("apiKeys").doc("k_1");

  // Reject plaintext / invalid hash
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("apiKeys").doc("k_bad")
      .set(validApiKey({ keyHash: "xm1_live_plaintext_secret" }))
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("apiKeys").doc("k_ghost")
      .set(validApiKey({ rawKey: "secret" }))
  );

  // Create valid hashed key
  await assertSucceeds(keyRef.set(validApiKey()));
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("apiKeys").get());

  // Cannot mutate hash
  await assertFails(keyRef.update({ keyHash: "b".repeat(64), updatedAt: new Date(Date.now() - 300) }));

  // Usage increment while active succeeds
  await assertSucceeds(
    keyRef.update({
      usageCount: 1,
      lastUsedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Revoke succeeds and locks further usage updates
  await assertSucceeds(keyRef.update({ status: "REVOKED", updatedAt: new Date(Date.now() - 200) }));
  await assertFails(
    keyRef.update({ usageCount: 2, lastUsedAt: new Date(Date.now() - 100), updatedAt: new Date(Date.now() - 100) })
  );
});

test("Knowledge entry workflow preserves verification-before-approval invariant", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = alice.collection("knowledgeEntries").doc("e_1");
  await assertSucceeds(ref.set(validEntry()));
  await assertFails(ref.update({ status: "APPROVED", reviewNote: "skip", updatedAt: new Date(Date.now() - 500) }));
  await assertSucceeds(
    ref.update({
      verificationStatus: "VERIFIED",
      confidenceScore: 91,
      evidenceSummary: "Verified",
      verificationSources: ["https://ar.wikipedia.org"],
      verifiedAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(ref.update({ status: "APPROVED", reviewNote: "OK", updatedAt: new Date(Date.now() - 200) }));
});
