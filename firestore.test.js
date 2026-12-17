const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CITIZEN_UID = "citizen_alice";
const CITIZEN_BOB_UID = "citizen_bob";
const RESCUE_UID = "rescue_leader_1";
const OTHER_RESCUE_UID = "rescue_leader_2";
const UNAPPROVED_UID = "unapproved_lead";
const ADMIN_EMAIL = "killihanshitha7@gmail.com";
const ADMIN_UID = "admin_user_1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("sosReports").get());
  await assertFails(unauthDb.collection("shelters").where("verified", "==", true).get());
  await assertFails(unauthDb.collection("users").doc(CITIZEN_UID).get());
  await assertFails(
    unauthDb.collection("sosReports").doc("sos_1").set({
      citizenId: CITIZEN_UID,
      disasterType: "Flood",
      assistanceTypes: ["Rescue / evacuation"],
      peopleCount: 4,
      injuredPresent: "NO",
      injuredCount: 0,
      latitude: 16.5,
      longitude: 80.6,
      gpsAccuracy: 12.0,
      locationSharingEnabled: true,
      priority: "HIGH",
      priorityScore: 70,
      assignedTeamId: "UNASSIGNED",
      authorizedUids: [],
      status: "SUBMITTED",
      dispatchedConfirmed: false,
      completedConfirmed: false,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile: PII isolated, role escalation blocked, future timestamp blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();
  const bobDb = testEnv.authenticatedContext(CITIZEN_BOB_UID).firestore();
  const created = pastDate(5000);

  // Valid citizen profile creation
  await assertSucceeds(
    aliceDb.collection("users").doc(CITIZEN_UID).set({
      userId: CITIZEN_UID,
      name: "Alice",
      phone: "+919999999999",
      email: "alice@example.com",
      role: "CITIZEN",
      teamId: "",
      preferredLanguage: "en",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cannot self-assign RESCUE_TEAM or ADMIN role
  await assertFails(
    bobDb.collection("users").doc(CITIZEN_BOB_UID).set({
      userId: CITIZEN_BOB_UID,
      name: "Bob",
      role: "ADMIN",
      teamId: "",
      preferredLanguage: "en",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cannot update role after creation
  await assertFails(
    aliceDb.collection("users").doc(CITIZEN_UID).update({
      role: "RESCUE_TEAM",
      updatedAt: pastDate(1000),
    })
  );

  // PII Blanket test: Bob cannot read Alice's profile
  await assertFails(bobDb.collection("users").doc(CITIZEN_UID).get());

  // Unfiltered users list fails
  await assertFails(bobDb.collection("users").get());
  await assertSucceeds(bobDb.collection("users").where("userId", "==", CITIZEN_BOB_UID).get());

  // Future timestamp rejected
  await assertFails(
    bobDb.collection("users").doc(CITIZEN_BOB_UID).set({
      userId: CITIZEN_BOB_UID,
      name: "Bob",
      role: "CITIZEN",
      teamId: "",
      preferredLanguage: "en",
      createdAt: new Date(Date.now() + 120000),
      updatedAt: created,
    })
  );
});

test("Email spoofing test: unverified admin email is rejected", async () => {
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  await assertFails(spoofAdminDb.collection("sosReports").get());
  await assertFails(
    spoofAdminDb.collection("jurisdictions").doc("jur_1").set({
      name: "Vijayawada Ward 4",
      type: "WARD",
      minLat: 16.4,
      maxLat: 16.6,
      minLng: 80.5,
      maxLng: 80.7,
      centerLat: 16.5,
      centerLng: 80.6,
      assignedTeamId: "team_1",
      assignedTeamName: "Delta Rescue",
      assignedMemberUids: [RESCUE_UID],
      ackTimeoutMinutes: 10,
      active: true,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Two-phone workflow: Rescue team registration, Admin approval, Citizen SOS, Dispatch, Completion", async () => {
  const rescueDb = testEnv.authenticatedContext(RESCUE_UID, {
    email: "leader@ndrf.gov.in",
    email_verified: true,
  }).firestore();
  const unapprovedDb = testEnv.authenticatedContext(UNAPPROVED_UID, {
    email: "lead2@sdma.gov.in",
    email_verified: true,
  }).firestore();
  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID, {
    email: "alice@gmail.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(CITIZEN_BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const t0 = pastDate(10000);

  // 1. Rescue user submits PENDING team registration
  await assertSucceeds(
    rescueDb.collection("rescueTeams").doc("team_delta").set({
      teamName: "Delta Flood Response",
      jurisdictionId: "jur_coastal",
      jurisdictionName: "Krishna Delta",
      village: "Gannavaram",
      district: "Krishna",
      leaderId: RESCUE_UID,
      memberIds: [RESCUE_UID],
      approvalStatus: "PENDING",
      contactPhone: "+91112",
      sharingLocation: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Rescue user cannot self-approve
  await assertFails(
    rescueDb.collection("rescueTeams").doc("team_delta").update({
      approvalStatus: "APPROVED",
      updatedAt: pastDate(5000),
    })
  );

  // Unapproved team submits pending request
  await assertSucceeds(
    unapprovedDb.collection("rescueTeams").doc("team_unapproved").set({
      teamName: "Unapproved Unit",
      jurisdictionId: "jur_coastal",
      jurisdictionName: "Krishna Delta",
      leaderId: UNAPPROVED_UID,
      memberIds: [UNAPPROVED_UID],
      approvalStatus: "PENDING",
      contactPhone: "+91000",
      sharingLocation: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // 2. Admin approves team_delta and creates jurisdiction
  await assertSucceeds(
    adminDb.collection("rescueTeams").doc("team_delta").update({
      approvalStatus: "APPROVED",
      updatedAt: pastDate(4000),
    })
  );

  await assertSucceeds(
    adminDb.collection("jurisdictions").doc("jur_coastal").set({
      name: "Krishna Delta",
      type: "DISTRICT",
      minLat: 16.0,
      maxLat: 17.0,
      minLng: 80.0,
      maxLng: 81.5,
      centerLat: 16.5,
      centerLng: 80.6,
      assignedTeamId: "team_delta",
      assignedTeamName: "Delta Flood Response",
      assignedMemberUids: [RESCUE_UID],
      ackTimeoutMinutes: 10,
      active: true,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // 3. Citizen cannot assign SOS to unapproved team
  await assertFails(
    citizenDb.collection("sosReports").doc("sos_bad").set({
      citizenId: CITIZEN_UID,
      disasterType: "Flood",
      assistanceTypes: ["Rescue / evacuation"],
      peopleCount: 4,
      injuredPresent: "NO",
      injuredCount: 0,
      latitude: 16.51,
      longitude: 80.64,
      gpsAccuracy: 8.5,
      locationSharingEnabled: true,
      priority: "HIGH",
      priorityScore: 75,
      jurisdictionId: "jur_coastal",
      assignedTeamId: "team_unapproved",
      assignedTeamName: "Unapproved Unit",
      authorizedUids: [UNAPPROVED_UID],
      status: "TEAM_ASSIGNED",
      dispatchedConfirmed: false,
      completedConfirmed: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // 4. Citizen creates valid SOS routed to approved team_delta
  await assertSucceeds(
    citizenDb.collection("sosReports").doc("sos_flood_1").set({
      citizenId: CITIZEN_UID,
      citizenName: "Alice",
      disasterType: "Flood",
      assistanceTypes: ["Rescue / evacuation", "Medical assistance"],
      peopleCount: 4,
      injuredPresent: "YES",
      injuredCount: 1,
      latitude: 16.51,
      longitude: 80.64,
      gpsAccuracy: 8.5,
      nearbyAddress: "Near Canal Bridge",
      locationSharingEnabled: true,
      lastLocationUpdate: t0,
      priority: "CRITICAL",
      priorityScore: 92,
      priorityReason: "Injured person in active flood",
      jurisdictionId: "jur_coastal",
      assignedTeamId: "team_delta",
      assignedTeamName: "Delta Flood Response",
      authorizedUids: [RESCUE_UID],
      status: "TEAM_ASSIGNED",
      dispatchedConfirmed: false,
      completedConfirmed: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Unrelated citizen Bob & other rescue team cannot read Alice's SOS
  await assertFails(bobDb.collection("sosReports").doc("sos_flood_1").get());
  const otherRescueDb = testEnv.authenticatedContext(OTHER_RESCUE_UID).firestore();
  await assertFails(otherRescueDb.collection("sosReports").doc("sos_flood_1").get());
  await assertFails(unapprovedDb.collection("sosReports").doc("sos_flood_1").get());

  // Citizen queries their own SOS; Rescue team queries authorizedUids
  await assertSucceeds(citizenDb.collection("sosReports").where("citizenId", "==", CITIZEN_UID).get());
  await assertSucceeds(rescueDb.collection("sosReports").where("authorizedUids", "array-contains", RESCUE_UID).get());
  await assertFails(citizenDb.collection("sosReports").get());

  // 5. Rescue team accepts and dispatches SOS
  await assertSucceeds(
    rescueDb.collection("sosReports").doc("sos_flood_1").update({
      status: "DISPATCHED",
      acceptedByUid: RESCUE_UID,
      acceptedAt: pastDate(3000),
      dispatchedConfirmed: true,
      dispatchedAt: pastDate(2500),
      updatedAt: pastDate(2500),
    })
  );

  // Rescue team CANNOT mark RESOLVED without completedConfirmed == true or closureOverrideReason
  await assertFails(
    rescueDb.collection("sosReports").doc("sos_flood_1").update({
      status: "RESOLVED",
      completedConfirmed: false,
      updatedAt: pastDate(2000),
    })
  );

  // Rescue team marks RESOLVED & CLOSED with completedConfirmed == true
  await assertSucceeds(
    rescueDb.collection("sosReports").doc("sos_flood_1").update({
      status: "CLOSED",
      completedConfirmed: true,
      completedAt: pastDate(1500),
      assistanceProvided: "Evacuated 4 people and treated 1 injury",
      updatedAt: pastDate(1500),
    })
  );

  // Terminal state lock: non-admin cannot mutate CLOSED SOS
  await assertFails(
    citizenDb.collection("sosReports").doc("sos_flood_1").update({
      additionalNotes: "Late edit",
      updatedAt: pastDate(500),
    })
  );
});

test("Verified Shelters & Restricted Missing Persons", async () => {
  const rescueDb = testEnv.authenticatedContext(RESCUE_UID, {
    email: "leader@ndrf.gov.in",
    email_verified: true,
  }).firestore();
  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();
  const bobDb = testEnv.authenticatedContext(CITIZEN_BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const t0 = pastDate(8000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("rescueTeams").doc("team_delta").set({
      teamName: "Delta Flood Response",
      jurisdictionId: "jur_coastal",
      jurisdictionName: "Krishna Delta",
      leaderId: RESCUE_UID,
      memberIds: [RESCUE_UID],
      approvalStatus: "APPROVED",
      contactPhone: "+91112",
      sharingLocation: false,
      createdAt: t0,
      updatedAt: t0,
    });
  });

  // Citizen cannot publish a verified shelter
  await assertFails(
    citizenDb.collection("shelters").doc("sh_fake").set({
      name: "Unverified Place",
      category: "SHELTER",
      address: "Main Road",
      latitude: 16.5,
      longitude: 80.6,
      capacity: 100,
      occupancy: 0,
      operationalStatus: "OPEN",
      verified: true,
      createdByUid: CITIZEN_UID,
      teamId: "UNASSIGNED",
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Approved rescue team publishes verified shelter; citizen lists verified == true
  await assertSucceeds(
    rescueDb.collection("shelters").doc("sh_1").set({
      name: "Govt High School Relief Camp",
      category: "RELIEF_CAMP",
      address: "MG Road, Vijayawada",
      latitude: 16.51,
      longitude: 80.65,
      contactDetails: "+918661000",
      capacity: 250,
      occupancy: 40,
      operationalStatus: "OPEN",
      facilities: "Water, First Aid, Generator",
      verified: true,
      verifiedByUid: RESCUE_UID,
      createdByUid: RESCUE_UID,
      teamId: "team_delta",
      lastVerifiedAt: t0,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  await assertSucceeds(citizenDb.collection("shelters").where("verified", "==", true).get());
  await assertFails(citizenDb.collection("shelters").get());

  // Missing person restricted visibility
  await assertSucceeds(
    citizenDb.collection("missingPersons").doc("mp_1").set({
      reporterId: CITIZEN_UID,
      personName: "Ramesh K",
      approximateAge: "68",
      description: "Elderly man wearing blue shirt near river embankment",
      lastKnownLat: 16.51,
      lastKnownLng: 80.64,
      status: "REPORTED",
      assignedTeamId: "team_delta",
      authorizedUids: [RESCUE_UID],
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Unrelated citizen Bob cannot read missing person case
  await assertFails(bobDb.collection("missingPersons").doc("mp_1").get());
  // Assigned rescue team can update status & sighting notes
  await assertSucceeds(
    rescueDb.collection("missingPersons").doc("mp_1").update({
      status: "SIGHTING_RECORDED",
      sightingNotes: "Reported safe near Ward 4 Relief Camp",
      updatedAt: pastDate(1000),
    })
  );
  // Admin can list all missing persons
  await assertSucceeds(adminDb.collection("missingPersons").get());
});

test("Verified rescue responder can view & claim UNASSIGNED citizen SOS; unauthorized users denied", async () => {
  const rescueDb = testEnv.authenticatedContext(RESCUE_UID, {
    email: "leader@ndrf.gov.in",
    email_verified: true,
  }).firestore();
  const unapprovedDb = testEnv.authenticatedContext(UNAPPROVED_UID, {
    email: "lead2@sdma.gov.in",
    email_verified: true,
  }).firestore();
  const citizenDb = testEnv.authenticatedContext(CITIZEN_UID).firestore();
  const bobDb = testEnv.authenticatedContext(CITIZEN_BOB_UID).firestore();
  const t0 = pastDate(8000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("rescueTeams").doc("team_delta").set({
      teamName: "Delta Flood Response",
      jurisdictionId: "jur_coastal",
      jurisdictionName: "Krishna Delta",
      leaderId: RESCUE_UID,
      memberIds: [RESCUE_UID],
      approvalStatus: "APPROVED",
      contactPhone: "+91112",
      sharingLocation: false,
      createdAt: t0,
      updatedAt: t0,
    });
    await ctx.firestore().collection("users").doc(RESCUE_UID).set({
      userId: RESCUE_UID,
      name: "Delta Responder",
      role: "RESCUE_TEAM",
      teamId: "team_delta",
      preferredLanguage: "en",
      createdAt: t0,
      updatedAt: t0,
    });
  });

  // Citizen submits SOS before jurisdiction is configured -> UNASSIGNED
  await assertSucceeds(
    citizenDb.collection("sosReports").doc("sos_unassigned").set({
      citizenId: CITIZEN_UID,
      citizenName: "Alice",
      disasterType: "Flood",
      assistanceTypes: ["Rescue / evacuation"],
      peopleCount: 3,
      injuredPresent: "NO",
      injuredCount: 0,
      latitude: 16.5234,
      longitude: 80.6123,
      gpsAccuracy: 10.0,
      nearbyAddress: "Bypass Road",
      locationSharingEnabled: true,
      lastLocationUpdate: t0,
      priority: "HIGH",
      priorityScore: 70,
      assignedTeamId: "UNASSIGNED",
      authorizedUids: [],
      status: "SUBMITTED",
      dispatchedConfirmed: false,
      completedConfirmed: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Approved responder can list UNASSIGNED SOS
  await assertSucceeds(rescueDb.collection("sosReports").where("assignedTeamId", "==", "UNASSIGNED").get());

  // Unrelated citizen & unapproved user cannot query UNASSIGNED SOS
  await assertFails(bobDb.collection("sosReports").where("assignedTeamId", "==", "UNASSIGNED").get());
  await assertFails(unapprovedDb.collection("sosReports").where("assignedTeamId", "==", "UNASSIGNED").get());

  // Verified responder claims UNASSIGNED SOS for team_delta
  await assertSucceeds(
    rescueDb.collection("sosReports").doc("sos_unassigned").update({
      status: "ACKNOWLEDGED",
      assignedTeamId: "team_delta",
      assignedTeamName: "Delta Flood Response",
      authorizedUids: [RESCUE_UID],
      acceptedByUid: RESCUE_UID,
      acceptedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
});

test("South Indian languages (ta/ml/kn), Official Gov Email Gate, and Citizen live tracking of approved Rescue Team", async () => {
  const citizenGmailDb = testEnv.authenticatedContext(CITIZEN_UID, {
    email: "personal.citizen@gmail.com",
    email_verified: true,
  }).firestore();
  const rescueGovDb = testEnv.authenticatedContext(RESCUE_UID, {
    email: "commander@tnsdma.gov.in",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const t0 = pastDate(8000);

  // Tamil language preference succeeds; invalid language rejected
  await assertSucceeds(
    citizenGmailDb.collection("users").doc(CITIZEN_UID).set({
      userId: CITIZEN_UID,
      name: "Karthik",
      role: "CITIZEN",
      teamId: "",
      preferredLanguage: "ta",
      createdAt: t0,
      updatedAt: t0,
    })
  );
  await assertSucceeds(
    citizenGmailDb.collection("users").doc(CITIZEN_UID).update({
      preferredLanguage: "ml",
      updatedAt: pastDate(4000),
    })
  );
  await assertSucceeds(
    citizenGmailDb.collection("users").doc(CITIZEN_UID).update({
      preferredLanguage: "kn",
      updatedAt: pastDate(2000),
    })
  );
  await assertFails(
    citizenGmailDb.collection("users").doc(CITIZEN_UID).update({
      preferredLanguage: "zz",
      updatedAt: pastDate(1000),
    })
  );

  // Personal @gmail.com user CANNOT register a rescue team (neither without contactEmail nor with @gmail.com contactEmail)
  await assertFails(
    citizenGmailDb.collection("rescueTeams").doc("team_fake").set({
      teamName: "Fake Citizen Unit",
      jurisdictionId: "jur_guindy",
      jurisdictionName: "Guindy Sector",
      leaderId: CITIZEN_UID,
      memberIds: [CITIZEN_UID],
      approvalStatus: "PENDING",
      contactPhone: "+91100",
      sharingLocation: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );
  await assertFails(
    citizenGmailDb.collection("rescueTeams").doc("team_fake_gmail").set({
      teamName: "Fake Gmail Unit",
      jurisdictionId: "jur_guindy",
      jurisdictionName: "Guindy Sector",
      leaderId: CITIZEN_UID,
      memberIds: [CITIZEN_UID],
      approvalStatus: "PENDING",
      contactPhone: "+91100",
      contactEmail: "citizen@gmail.com",
      sharingLocation: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Custom non-Gmail rescue domain/email (e.g. name.rescue1.com) CAN submit a PENDING team registration
  await assertSucceeds(
    citizenGmailDb.collection("rescueTeams").doc("team_custom_domain").set({
      teamName: "Custom Rescue Unit 1",
      jurisdictionId: "jur_guindy",
      jurisdictionName: "Guindy Sector",
      leaderId: CITIZEN_UID,
      memberIds: [CITIZEN_UID],
      approvalStatus: "PENDING",
      contactPhone: "+91108",
      contactEmail: "name.rescue1.com",
      sharingLocation: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Verified official gov / custom account CAN register a rescue team
  await assertSucceeds(
    rescueGovDb.collection("rescueTeams").doc("team_guindy").set({
      teamName: "TNSDMA Guindy Rapid Unit",
      jurisdictionId: "jur_guindy",
      jurisdictionName: "Guindy - Anna Univ",
      leaderId: RESCUE_UID,
      memberIds: [RESCUE_UID],
      approvalStatus: "PENDING",
      contactPhone: "+91441070",
      sharingLocation: false,
      createdAt: t0,
      updatedAt: t0,
    })
  );

  // Citizen CANNOT get PENDING team, and CANNOT list teams
  await assertFails(citizenGmailDb.collection("rescueTeams").doc("team_guindy").get());
  await assertFails(citizenGmailDb.collection("rescueTeams").get());

  // After Government Admin approves team, Citizen CAN get the specific approved team doc for live GPS tracking
  await assertSucceeds(
    adminDb.collection("rescueTeams").doc("team_guindy").update({
      approvalStatus: "APPROVED",
      teamLat: 13.0109,
      teamLng: 80.2354,
      sharingLocation: true,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(citizenGmailDb.collection("rescueTeams").doc("team_guindy").get());
  await assertFails(citizenGmailDb.collection("rescueTeams").get());
});

