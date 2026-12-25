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
const SPACE_ID = "space_alice_1";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

async function seedSpace(uid = ALICE_UID, spaceId = SPACE_ID) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("spaces").doc(spaceId).set({
      ownerId: uid,
      spaceName: "Sundaram Family",
      selfPersonId: "p_self",
      memberUids: [uid],
      createdAt: pastDate(20000),
      updatedAt: pastDate(20000),
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedSpace();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("spaces").doc(SPACE_ID).get());
  await assertFails(
    unauthDb.collection("spaces").doc(SPACE_ID).collection("persons").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      primaryLanguage: "en",
      secondaryLanguage: "ta",
      themeMode: "SYSTEM",
      rtlPreviewEnabled: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile isolation and strict schema validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      primaryLanguage: "en",
      secondaryLanguage: "ta",
      comparisonLanguages: ["hi", "te"],
      countryCode: "IN",
      regionCode: "TN",
      themeMode: "LIGHT",
      rtlPreviewEnabled: false,
      defaultSpaceId: SPACE_ID,
      createdAt: pastDate(10000),
      updatedAt: pastDate(10000),
    })
  );

  // Bob cannot read or overwrite Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(),
    })
  );

  // Reject future timestamp and ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice 2",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(),
    })
  );
});

test("Spaces, trees, persons, relationships, and custom templates CRUD + query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(15000);

  await assertSucceeds(
    aliceDb.collection("spaces").doc(SPACE_ID).set({
      ownerId: ALICE_UID,
      spaceName: "Sundaram Family",
      selfPersonId: "p_self",
      memberUids: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered list succeeds; unfiltered list fails
  await assertSucceeds(
    aliceDb
      .collection("spaces")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(aliceDb.collection("spaces").get());

  // Create tree
  await assertSucceeds(
    aliceDb.collection("spaces").doc(SPACE_ID).collection("trees").doc("tree_1").set({
      spaceId: SPACE_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      treeName: "Father's Family",
      description: "Paternal lineage",
      branchCategory: "PATERNAL",
      referencePersonId: "p_self",
      rootPersonIds: ["p_gf"],
      personIds: ["p_self", "p_gf"],
      archived: false,
      approvalRequired: false,
      version: 1,
      updatedBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create person (no `id` field!)
  await assertSucceeds(
    aliceDb.collection("spaces").doc(SPACE_ID).collection("persons").doc("p_self").set({
      spaceId: SPACE_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      fullName: "Karthik",
      gender: "MALE",
      birthOrder: "ELDER",
      birthOrderRank: 1,
      living: true,
      hiddenFromGuests: false,
      version: 1,
      updatedBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject payload containing @DocumentId `id` field
  await assertFails(
    aliceDb.collection("spaces").doc(SPACE_ID).collection("persons").doc("p_bad").set({
      id: "p_bad",
      spaceId: SPACE_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      fullName: "Bad",
      gender: "MALE",
      birthOrder: "UNKNOWN",
      living: true,
      hiddenFromGuests: false,
      version: 1,
      updatedBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Create custom relationship
  await assertSucceeds(
    aliceDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("relationships")
      .doc("rel_custom_1")
      .set({
        spaceId: SPACE_ID,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        personAId: "p_self",
        personBId: "p_mentor",
        relationshipType: "CUSTOM",
        biologicalStatus: "CEREMONIAL",
        partnershipStatus: "NONE",
        customForwardLabel: "Godson",
        customInverseLabel: "Godfather",
        symmetric: false,
        customCategory: "Ceremonial",
        customColorToken: "GOLD",
        customLineStyle: "DASHED",
        version: 1,
        updatedBy: ALICE_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Create custom relation template
  await assertSucceeds(
    aliceDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("customTemplates")
      .doc("tpl_1")
      .set({
        spaceId: SPACE_ID,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        templateName: "Godparent",
        forwardLabel: "Godparent",
        inverseLabel: "Godchild",
        symmetric: false,
        categoryTag: "Ceremonial",
        colorToken: "GOLD",
        lineStyle: "DASHED",
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Bob cannot read or write Alice's space subcollections
  await assertFails(
    bobDb.collection("spaces").doc(SPACE_ID).collection("persons").doc("p_self").get()
  );
  await assertFails(
    bobDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("persons")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
});

test("Private contacts PII is strictly isolated to ownerId even among space members", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const ts = pastDate(20000);
    await db.collection("spaces").doc(SPACE_ID).set({
      ownerId: ALICE_UID,
      spaceName: "Shared Space",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    });
    await db
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("privateContacts")
      .doc("p_self")
      .set({
        spaceId: SPACE_ID,
        ownerId: ALICE_UID,
        personId: "p_self",
        phone: "+91-9999999999",
        email: "alice@example.com",
        privateNotes: "Private note",
        createdAt: ts,
        updatedAt: ts,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("privateContacts")
      .where("ownerId", "==", ALICE_UID)
      .get()
  );
  // Even though Bob is in memberUids of the space, he CANNOT read Alice's privateContacts!
  await assertFails(
    bobDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("privateContacts")
      .doc("p_self")
      .get()
  );
  await assertFails(
    bobDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("privateContacts")
      .where("ownerId", "==", ALICE_UID)
      .get()
  );
});

test("Calling names, events, memories, and invitations security boundaries", async () => {
  await seedSpace();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("callingNames")
      .doc("cn_1")
      .set({
        spaceId: SPACE_ID,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        targetType: "PERSON",
        targetId: "p_uncle",
        languageCode: "ta",
        callingName: "சின்னப்பா",
        transliteration: "Chinnappa",
        pronunciation: "chin-nap-paa",
        familyTradition: "Kongu Tamil",
        preferred: true,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("events")
      .doc("ev_1")
      .set({
        spaceId: SPACE_ID,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        personId: "p_self",
        title: "Karthik's Birthday",
        eventType: "BIRTHDAY",
        eventDate: "1995-05-14",
        timezoneId: "Asia/Kolkata",
        reminderEnabled: true,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("memories")
      .doc("mem_1")
      .set({
        spaceId: SPACE_ID,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        title: "Pongal 2024 Gathering",
        description: "Whole family met in Madurai.",
        memoryType: "TRADITION",
        eventDate: "2024-01-15",
        linkedPersonIds: ["p_self"],
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb.collection("invitations").doc("inv_1").set({
      spaceId: SPACE_ID,
      treeId: "tree_1",
      ownerId: ALICE_UID,
      role: "EDITOR",
      tokenHash: "abc123def45678901234",
      status: "PENDING",
      expiresAtMillis: Date.now() + 86400000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("invitations").doc("inv_1").get());
});

test("Lending items CRUD, schema validation, filtered queries, and isolation", async () => {
  await seedSpace();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("lendingItems")
      .doc("lend_1")
      .set({
        spaceId: SPACE_ID,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        personId: "p_friend",
        personNameSnapshot: "Arjun",
        direction: "LENT",
        itemName: "Solder Kit",
        notes: "With extra rosin core wire",
        givenOrTakenDate: "2026-12-01",
        returnDate: "2026-12-10",
        returned: false,
        version: 1,
        updatedBy: ALICE_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Filtered list succeeds; unfiltered fails
  await assertSucceeds(
    aliceDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("lendingItems")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(
    aliceDb.collection("spaces").doc(SPACE_ID).collection("lendingItems").get()
  );

  // Partial update to mark returned succeeds
  await assertSucceeds(
    aliceDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("lendingItems")
      .doc("lend_1")
      .update({
        returned: true,
        version: 2,
        updatedBy: ALICE_UID,
        updatedAt: pastDate(1000),
      })
  );

  // Reject invalid direction or empty itemName or @DocumentId `id`
  await assertFails(
    aliceDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("lendingItems")
      .doc("lend_bad_dir")
      .set({
        spaceId: SPACE_ID,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        direction: "STOLEN",
        itemName: "Pen",
        returned: false,
        version: 1,
        updatedBy: ALICE_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );
  await assertFails(
    aliceDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("lendingItems")
      .doc("lend_bad_id")
      .set({
        id: "lend_bad_id",
        spaceId: SPACE_ID,
        ownerId: ALICE_UID,
        memberUids: [ALICE_UID],
        direction: "BORROWED",
        itemName: "Bag",
        returned: false,
        version: 1,
        updatedBy: ALICE_UID,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Bob cannot read or update Alice's lending records
  await assertFails(
    bobDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("lendingItems")
      .doc("lend_1")
      .get()
  );
  await assertFails(
    bobDb
      .collection("spaces")
      .doc(SPACE_ID)
      .collection("lendingItems")
      .doc("lend_1")
      .delete()
  );
});

test("Hardened defenses: block cross-tenant injection, memberUids hijacking, forged invites, and unsafe URIs", async () => {
  await seedSpace();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  // 1. Cross-tenant injection: Bob cannot create a person/memory/privateContact inside Alice's space
  await assertFails(
    bobDb.collection("spaces").doc(SPACE_ID).collection("persons").doc("p_injected").set({
      spaceId: SPACE_ID,
      ownerId: BOB_UID,
      memberUids: [BOB_UID],
      fullName: "Attacker",
      gender: "MALE",
      birthOrder: "UNKNOWN",
      living: true,
      hiddenFromGuests: false,
      version: 1,
      updatedBy: BOB_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 2. Forged invitation: Bob cannot create an ADMIN invitation pointing to Alice's space
  await assertFails(
    bobDb.collection("invitations").doc("inv_forged").set({
      spaceId: SPACE_ID,
      treeId: "tree_1",
      ownerId: BOB_UID,
      role: "ADMIN",
      tokenHash: "forgedhashvalue1234567890",
      status: "PENDING",
      expiresAtMillis: Date.now() + 86400000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. Unsafe URI scheme blocked in Person & Memory documents
  await assertFails(
    aliceDb.collection("spaces").doc(SPACE_ID).collection("persons").doc("p_xss").set({
      spaceId: SPACE_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      fullName: "Bad URI",
      gender: "FEMALE",
      birthOrder: "UNKNOWN",
      living: true,
      photoUri: "javascript:alert(1)",
      hiddenFromGuests: false,
      version: 1,
      updatedBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 4. Collaborator cannot hijack memberUids or spoof updatedBy on shared documents
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("spaces").doc(SPACE_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
    });
    await db.collection("spaces").doc(SPACE_ID).collection("persons").doc("p_shared").set({
      spaceId: SPACE_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID, BOB_UID],
      fullName: "Shared Elder",
      gender: "MALE",
      birthOrder: "ELDER",
      living: true,
      hiddenFromGuests: false,
      version: 1,
      updatedBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Bob cannot drop Alice from memberUids
  await assertFails(
    bobDb.collection("spaces").doc(SPACE_ID).collection("persons").doc("p_shared").update({
      memberUids: [BOB_UID],
      version: 2,
      updatedBy: BOB_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot spoof updatedBy as Alice
  await assertFails(
    bobDb.collection("spaces").doc(SPACE_ID).collection("persons").doc("p_shared").update({
      nickname: "Hijacked",
      version: 2,
      updatedBy: ALICE_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Legitimate collaborator update with own updatedBy succeeds
  await assertSucceeds(
    bobDb.collection("spaces").doc(SPACE_ID).collection("persons").doc("p_shared").update({
      nickname: "Thatha",
      version: 2,
      updatedBy: BOB_UID,
      updatedAt: pastDate(1000),
    })
  );

  // Removing Bob from parent space immediately revokes subcollection writes
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("spaces").doc(SPACE_ID).update({
      memberUids: [ALICE_UID],
    });
  });
  await assertFails(
    bobDb.collection("spaces").doc(SPACE_ID).collection("persons").doc("p_shared").update({
      nickname: "Revoked",
      version: 3,
      updatedBy: BOB_UID,
      updatedAt: pastDate(500),
    })
  );
});

test("Sub-tree links and person age/place optional fields validate properly", async () => {
  await seedSpace();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("spaces").doc(SPACE_ID).collection("trees").doc("sub_tree_1").set({
      spaceId: SPACE_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      treeName: "Ramaswamy Sub-Tree",
      branchCategory: "EXTENDED",
      referencePersonId: "p_rama",
      parentTreeId: "tree_main",
      anchorPersonId: "p_rama",
      rootPersonIds: ["p_rama"],
      personIds: ["p_rama"],
      archived: false,
      approvalRequired: false,
      version: 1,
      updatedBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("spaces").doc(SPACE_ID).collection("persons").doc("p_rama").set({
      spaceId: SPACE_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      fullName: "Ramaswamy",
      gender: "MALE",
      age: "53",
      place: "Pollachi North",
      birthOrder: "ELDER",
      birthOrderRank: 3,
      living: true,
      hiddenFromGuests: false,
      version: 1,
      updatedBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    aliceDb.collection("spaces").doc(SPACE_ID).collection("persons").doc("p_bad_age").set({
      spaceId: SPACE_ID,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      fullName: "Oversized Age",
      gender: "MALE",
      age: "123456789012345678901234567890123",
      birthOrder: "UNKNOWN",
      living: true,
      hiddenFromGuests: false,
      version: 1,
      updatedBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});



