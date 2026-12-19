const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
let firebaseCompat;
try {
  firebaseCompat = require("firebase/compat/app");
  require("firebase/compat/firestore");
} catch {
  firebaseCompat = require("/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/compat/app");
  require("/usr/local/lib/node_modules/@firebase/rules-unit-testing/node_modules/firebase/compat/firestore");
}
const FieldValue = firebaseCompat.firestore.FieldValue;

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("rides").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("addresses").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("supportTickets").get());
});

test("Resident profile: owner create, partial update, cross-user denial, and shadow update rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أحمد محمود",
      email: "ahmed@example.com",
      phoneVerified: false,
      city: "الفيوم",
      passkeyEnabled: false,
      driverModeActive: false,
      notificationsEnabled: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner read succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());

  // Cross-user PII read & write fail
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" }));

  // Owner partial update succeeds for permitted profile fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      phoneNumber: "01012345678",
      emergencyContactName: "منى محمود",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Changing phoneVerified directly without Phone Auth fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      phoneVerified: true,
      updatedAt: new Date(Date.now() - 750),
    })
  );

  // Shadow update with rating (protected field) or extra ghost field fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      rating: 5.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt change fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Rides subcollection: Dreamland Kotlin-mirrored create, owner cancellation, terminal state locking, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 10000);

  const serverTs = () => FieldValue.serverTimestamp();
  const rideRef = aliceDb.collection("users").doc(ALICE_UID).collection("rides").doc("ride_1");
  const pinRef = rideRef.collection("private").doc("pickup_pin");
  const createBatch = aliceDb.batch();
  createBatch.set(rideRef, {
    userId: ALICE_UID,
    pickupName: "بوابة (1) الرئيسية - دريم لاند",
    pickupLat: 29.9756,
    pickupLng: 30.9968,
    destinationName: "مول مصر (Mall of Egypt)",
    destinationLat: 29.9718,
    destinationLng: 31.0169,
    distanceKm: 2.5,
    durationMinutes: 10,
    fareEgp: 75,
    vehicleType: "shuttle",
    rideMode: "private",
    passengerCount: 1,
    seatsAvailable: 4,
    pinVersion: 2,
    pinAttempts: 0,
    buildingDetails: "",
    status: "searching",
    createdAt: serverTs(),
    updatedAt: serverTs(),
  });
  createBatch.set(pinRef, {
    code: "4821",
    attempts: 0,
    createdAt: serverTs(),
  });
  await assertSucceeds(createBatch.commit());

  // Reject payload containing `id` field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rides").doc("ride_bad").set({
      id: "ride_bad",
      userId: ALICE_UID,
      pickupName: "بوابة 1",
      pickupLat: 29.9756,
      pickupLng: 30.9968,
      destinationName: "مول مصر",
      destinationLat: 29.9718,
      destinationLng: 31.0169,
      distanceKm: 2.5,
      durationMinutes: 10,
      fareEgp: 75,
      vehicleType: "shuttle",
      rideMode: "private",
      passengerCount: 1,
      seatsAvailable: 4,
      pinVersion: 2,
      pinAttempts: 0,
      buildingDetails: "",
      status: "searching",
      createdAt: serverTs(),
      updatedAt: serverTs(),
    })
  );

  // Rider cannot self-assign a ride directly without approved driver permissions
  await assertFails(
    rideRef.update({
      status: "assigned",
      driverName: "كابتن مزيف",
      updatedAt: new Date(Date.now() - 4000),
    })
  );

  // Rider can cancel searching ride
  await assertSucceeds(
    rideRef.update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Terminal state lock: subsequent update fails
  await assertFails(
    rideRef.update({
      status: "searching",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List query succeeds for owner and fails for cross-user
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("rides").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("rides").get());
});

test("Single-phone same-UID testing: rider requests ride then switches to approved driver and completes full lifecycle", async () => {
  const SINGLE_UID = "single_phone_uid_777";
  const singleDb = testEnv.authenticatedContext(SINGLE_UID).firestore(); // No custom claims yet (real Spark client behavior)
  const ride1Ref = singleDb.collection("users").doc(SINGLE_UID).collection("rides").doc("ride_sp_1");
  const ride2Ref = singleDb.collection("users").doc(SINGLE_UID).collection("rides").doc("ride_sp_2");
  const pin2Ref = ride2Ref.collection("private").doc("pickup_pin");
  const driverRef = singleDb.collection("drivers").doc(SINGLE_UID);

  // Seed approved driver profile & application (as created by admin approval)
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.doc(`users/${SINGLE_UID}/driverApplications/current`).set({
      userId: SINGLE_UID,
      status: "approved",
      fleetNumber: "DL-12",
      plateNumber: "ف ي م 1234",
      vehicleColor: "أزرق",
    });
    await adminDb.doc(`drivers/${SINGLE_UID}`).set({
      id: SINGLE_UID,
      userId: SINGLE_UID,
      fullName: "كابتن يوسف",
      phoneNumber: "01012345678",
      company: "elfayomy",
      carNumber: "DL-12",
      plateNumber: "ف ي م 1234",
      vehicleModel: "سوزوكي إسبريسو",
      status: "offline",
      lat: 29.97,
      lng: 31.0,
      heading: 0.0,
      shiftId: "shift_06",
      verificationStatus: "approved",
      updatedAt: Date.now() - 5000,
    });
  });

  // 1. Driver goes online & publishes GPS & mirrors to public_drivers
  await assertSucceeds(driverRef.update({ status: "available", updatedAt: Date.now() }));
  await assertSucceeds(driverRef.update({
    lat: 29.974, lng: 30.998, heading: 90.0,
    locationUpdatedAt: Date.now(), updatedAt: Date.now(),
  }));
  await assertSucceeds(singleDb.collection("public_drivers").doc(SINGLE_UID).set({
    id: SINGLE_UID, fullName: "كابتن يوسف", status: "available",
    lat: 29.974, lng: 30.998, heading: 90.0,
    verificationStatus: "approved", locationUpdatedAt: Date.now(), updatedAt: Date.now(),
  }));

  // 2. Same user (as Rider) creates ride 1 and declines it as Driver
  await assertSucceeds(ride1Ref.set({
    userId: SINGLE_UID,
    pickupName: "بوابة 1", pickupLat: 29.9756, pickupLng: 30.9968,
    destinationName: "مول مصر", destinationLat: 29.9718, destinationLng: 31.0169,
    distanceKm: 2.5, durationMinutes: 10, fareEgp: 75,
    vehicleType: "shuttle", rideMode: "private", passengerCount: 1, seatsAvailable: 4,
    pinVersion: 2, pinAttempts: 0, buildingDetails: "", status: "searching",
    createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp(),
  }));
  await assertSucceeds(ride1Ref.update({
    declinedDriverIds: [SINGLE_UID],
    targetDriverId: null, targetDriverExpiresAt: null,
    nearestDriverId: null, vehicleId: null,
    updatedAt: FieldValue.serverTimestamp(),
  }));

  // 3. Same user (as Rider) creates ride 2 + pickup PIN in batch
  const batch2 = singleDb.batch();
  batch2.set(ride2Ref, {
    userId: SINGLE_UID,
    pickupName: "بوابة 1", pickupLat: 29.9756, pickupLng: 30.9968,
    destinationName: "مول مصر", destinationLat: 29.9718, destinationLng: 31.0169,
    distanceKm: 2.5, durationMinutes: 10, fareEgp: 75,
    vehicleType: "shuttle", rideMode: "private", passengerCount: 1, seatsAvailable: 4,
    pinVersion: 2, pinAttempts: 0, buildingDetails: "", status: "searching",
    createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp(),
  });
  batch2.set(pin2Ref, { code: "5924", attempts: 0, createdAt: FieldValue.serverTimestamp() });
  await assertSucceeds(batch2.commit());

  // 4. CollectionGroup list query works
  await assertSucceeds(singleDb.collectionGroup("rides").where("status", "==", "searching").limit(25).get());
  await assertSucceeds(singleDb.collectionGroup("rides").where("driverId", "==", SINGLE_UID).limit(40).get());

  // 5. Same user (as Driver) accepts ride 2 atomically via transaction-style batch
  const acceptBatch = singleDb.batch();
  acceptBatch.update(ride2Ref, {
    status: "assigned", driverId: SINGLE_UID,
    driverName: "كابتن يوسف", vehiclePlate: "ف ي م 1234",
    vehicleModel: "سوزوكي • عربية DL-12", vehicleId: null,
    driverLat: 29.974, driverLng: 30.998,
    driverLocationUpdatedAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });
  acceptBatch.update(driverRef, { status: "busy", currentGateId: null, updatedAt: Date.now() });
  await assertSucceeds(acceptBatch.commit());

  // 6. Driver updates live GPS on ride
  await assertSucceeds(ride2Ref.update({
    driverLat: 29.975, driverLng: 30.997,
    driverLocationUpdatedAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  }));

  // 7. Driver marks arrived
  await assertSucceeds(ride2Ref.update({
    status: "arrived",
    arrivedAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  }));

  // 8. Wrong PIN attempt increments counter, then right PIN starts trip & deletes PIN
  await assertSucceeds(ride2Ref.update({
    pinAttempt: "0000", pinAttempts: 1,
    pinLastAttemptAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  }));
  const startBatch = singleDb.batch();
  startBatch.update(ride2Ref, {
    status: "in_progress", waitingDurationSeconds: 12,
    pinAttempt: "5924", pinAttempts: 1,
    updatedAt: FieldValue.serverTimestamp(),
  });
  startBatch.delete(pin2Ref);
  await assertSucceeds(startBatch.commit());

  // 9. Driver completes ride & becomes available again
  const completeBatch = singleDb.batch();
  completeBatch.update(ride2Ref, {
    status: "completed", fareCollected: true,
    updatedAt: FieldValue.serverTimestamp(),
  });
  completeBatch.update(driverRef, { status: "available", updatedAt: Date.now() });
  await assertSucceeds(completeBatch.commit());
});

test("Approved linked driver (linkedDriverId != uid) with activeVehicleId can accept, run, and complete ride", async () => {
  const DRIVER_UID = "linked_driver_uid";
  const LINKED_DRIVER_ID = "fleet_car_99";
  const VEHICLE_ID = "veh_approved_99";
  const RIDER_UID = "rider_uid_99";
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const rideRef = driverDb.collection("users").doc(RIDER_UID).collection("rides").doc("ride_linked_1");
  const pinRef = rideRef.collection("private").doc("pickup_pin");
  const driverRef = driverDb.collection("drivers").doc(LINKED_DRIVER_ID);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.doc(`users/${DRIVER_UID}/driverApplications/current`).set({
      userId: DRIVER_UID, status: "approved", linkedDriverId: LINKED_DRIVER_ID,
    });
    await adminDb.doc(`drivers/${LINKED_DRIVER_ID}`).set({
      id: LINKED_DRIVER_ID, userId: DRIVER_UID, fullName: "كابتن linked",
      phoneNumber: "01099887766", company: "elfayomy", carNumber: "99",
      plateNumber: "س ص 99", activeVehicleId: VEHICLE_ID,
      status: "available", lat: 29.97, lng: 31.0, heading: 0.0,
      shiftId: "shift_06", verificationStatus: "approved", updatedAt: Date.now(),
    });
    await adminDb.doc(`drivers/${LINKED_DRIVER_ID}/vehicles/${VEHICLE_ID}`).set({
      driverId: LINKED_DRIVER_ID, status: "approved",
    });
    await adminDb.doc(`users/${RIDER_UID}/rides/ride_linked_1`).set({
      userId: RIDER_UID,
      pickupName: "بوابة 2", pickupLat: 29.9756, pickupLng: 30.9968,
      destinationName: "مول مصر", destinationLat: 29.9718, destinationLng: 31.0169,
      distanceKm: 2.0, durationMinutes: 8, fareEgp: 50,
      vehicleType: "shuttle", rideMode: "private", passengerCount: 1, seatsAvailable: 4,
      pinVersion: 2, pinAttempts: 0, buildingDetails: "", status: "searching",
      createdAt: new Date(Date.now() - 5000), updatedAt: new Date(Date.now() - 5000),
    });
    await adminDb.doc(`users/${RIDER_UID}/rides/ride_linked_1/private/pickup_pin`).set({
      code: "7741", attempts: 0, createdAt: new Date(Date.now() - 5000),
    });
  });

  // Accept with matching activeVehicleId succeeds; mismatched vehicleId fails
  await assertFails(rideRef.update({
    status: "assigned", driverId: LINKED_DRIVER_ID,
    driverName: "كابتن linked", vehiclePlate: "س ص 99",
    vehicleModel: "سوزوكي", vehicleId: "wrong_veh",
    driverLat: 29.97, driverLng: 31.0,
    driverLocationUpdatedAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  }));

  const acceptBatch = driverDb.batch();
  acceptBatch.update(rideRef, {
    status: "assigned", driverId: LINKED_DRIVER_ID,
    driverName: "كابتن linked", vehiclePlate: "س ص 99",
    vehicleModel: "سوزوكي", vehicleId: VEHICLE_ID,
    driverLat: 29.97, driverLng: 31.0,
    driverLocationUpdatedAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });
  acceptBatch.update(driverRef, { status: "busy", updatedAt: Date.now() });
  await assertSucceeds(acceptBatch.commit());

  await assertSucceeds(driverDb.collectionGroup("rides").where("driverId", "==", LINKED_DRIVER_ID).limit(40).get());
  await assertSucceeds(rideRef.update({ status: "arrived", arrivedAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp() }));

  const startBatch = driverDb.batch();
  startBatch.update(rideRef, {
    status: "in_progress", waitingDurationSeconds: 5,
    pinAttempt: "7741", pinAttempts: 0,
    updatedAt: FieldValue.serverTimestamp(),
  });
  startBatch.delete(pinRef);
  await assertSucceeds(startBatch.commit());

  const doneBatch = driverDb.batch();
  doneBatch.update(rideRef, { status: "completed", fareCollected: true, updatedAt: FieldValue.serverTimestamp() });
  doneBatch.update(driverRef, { status: "available", updatedAt: Date.now() });
  await assertSucceeds(doneBatch.commit());
});

test("Driver rejection releases only its own offer and excludes that driver from reassignment", async () => {
  const uid = "driver_uid_a";
  const driverId = "driver_a";
  const passengerId = "passenger_uid";
  const rideRefPath = `users/${passengerId}/rides/ride_reject_1`;
  const driverDb = testEnv.authenticatedContext(uid, { driver: true, driverId }).firestore();
  const otherDriverDb = testEnv.authenticatedContext("driver_uid_b", { driver: true, driverId: "driver_b" }).firestore();
  const now = new Date();

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.doc(`drivers/${driverId}`).set({
      id: driverId, userId: uid, status: "available", verificationStatus: "approved",
      activeVehicleId: "vehicle_a", fullName: "سائق أ", vehicleModel: "سوزوكي", carNumber: "1",
    });
    await adminDb.doc("drivers/driver_b").set({
      id: "driver_b", userId: "driver_uid_b", status: "available", verificationStatus: "approved",
      activeVehicleId: "vehicle_b", fullName: "سائق ب", vehicleModel: "سوزوكي", carNumber: "2",
    });
    await adminDb.doc(rideRefPath).set({
      userId: passengerId, pickupName: "نقطة الالتقاء", pickupLat: 29.97, pickupLng: 31.0,
      destinationName: "الوجهة", destinationLat: 29.971, destinationLng: 31.001,
      distanceKm: 1, durationMinutes: 5, fareEgp: 20, vehicleType: "shuttle",
      status: "searching", targetDriverId: driverId,
      targetDriverExpiresAt: new Date(Date.now() + 60_000),
      createdAt: now, updatedAt: now,
    });
  });

  const rideRef = driverDb.doc(rideRefPath);
  await assertFails(otherDriverDb.doc(rideRefPath).update({
    declinedDriverIds: ["driver_b"], targetDriverId: null, targetDriverExpiresAt: null,
    nearestDriverId: null, vehicleId: null, updatedAt: new Date(),
  }));

  await assertSucceeds(rideRef.update({
    declinedDriverIds: [driverId], targetDriverId: null, targetDriverExpiresAt: null,
    nearestDriverId: null, vehicleId: null, updatedAt: new Date(),
  }));

  const reassignment = {
    status: "assigned", driverId, driverName: "سائق أ", vehiclePlate: "ABC 123",
    vehicleModel: "سوزوكي", vehicleId: "vehicle_a", driverLat: 29.97, driverLng: 31.0,
    driverLocationUpdatedAt: new Date(), updatedAt: new Date(),
  };
  await assertFails(rideRef.update(reassignment));

  let persisted;
  await testEnv.withSecurityRulesDisabled(async (context) => {
    persisted = await context.firestore().doc(rideRefPath).get();
  });
  if (persisted.get("status") !== "searching" || !persisted.get("declinedDriverIds")?.includes(driverId)) {
    throw new Error("Decline must release the offer while preserving the passenger's searching ride.");
  }
});

test("Driver cannot reject a ride currently offered to a different driver", async () => {
  const uid = "driver_uid_b";
  const driverId = "driver_b";
  const passengerId = "passenger_uid";
  const rideRefPath = `users/${passengerId}/rides/ride_targeted`;
  const driverDb = testEnv.authenticatedContext(uid, { driver: true, driverId }).firestore();
  const now = new Date();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.doc(`drivers/${driverId}`).set({ id: driverId, userId: uid, status: "available", verificationStatus: "approved" });
    await adminDb.doc(rideRefPath).set({
      userId: passengerId, createdAt: now, updatedAt: now, status: "searching",
      targetDriverId: "driver_a", targetDriverExpiresAt: new Date(Date.now() + 60_000),
      declinedDriverIds: [],
    });
  });
  await assertFails(driverDb.doc(rideRefPath).update({
    declinedDriverIds: [driverId], targetDriverId: null, targetDriverExpiresAt: null,
    nearestDriverId: null, vehicleId: null, updatedAt: new Date(),
  }));
});

test("A rider can finish an unanswered search only after the five-minute timeout", async () => {
  const uid = "passenger_timeout_uid";
  const riderDb = testEnv.authenticatedContext(uid).firestore();
  const oldRidePath = `users/${uid}/rides/old_search`;
  const recentRidePath = `users/${uid}/rides/recent_search`;
  const now = Date.now();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    const ride = (createdAt) => ({
      userId: uid, pickupName: "الانطلاق", pickupLat: 29.97, pickupLng: 31.0,
      destinationName: "الوجهة", destinationLat: 29.971, destinationLng: 31.001,
      distanceKm: 1, durationMinutes: 5, fareEgp: 20, vehicleType: "shuttle",
      status: "searching", createdAt, updatedAt: createdAt,
    });
    await adminDb.doc(oldRidePath).set(ride(new Date(now - 6 * 60_000)));
    await adminDb.doc(recentRidePath).set(ride(new Date(now - 60_000)));
  });

  await assertSucceeds(riderDb.doc(oldRidePath).update({
    status: "no_drivers_available", updatedAt: new Date(),
  }));
  await assertFails(riderDb.doc(recentRidePath).update({
    status: "no_drivers_available", updatedAt: new Date(),
  }));
});

test("Saved addresses, notifications, and support tickets: CRUD and bounds enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Addresses CRUD
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("addresses").doc("addr_home").set({
      userId: ALICE_UID,
      label: "المنزل",
      addressText: "حي المسلة، الفيوم",
      category: "home",
      latitude: 29.3145,
      longitude: 30.8482,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("addresses").doc("addr_home").update({
      label: "البيت",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("addresses").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("addresses").doc("addr_home").delete()
  );

  // Notifications create & mark read
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").set({
      userId: ALICE_UID,
      title: "مرحباً بك في الفيومي شاتل",
      body: "حسابك جاهز لطلب أول رحلة.",
      category: "system",
      read: false,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_1").update({
      read: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Support tickets create (immutable after creation)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("supportTickets").doc("ticket_1").set({
      userId: ALICE_UID,
      subject: "استفسار حول مسار الرحلة",
      message: "أرغب في معرفة مواعيد الشاتل المسائية.",
      category: "trip",
      status: "open",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("supportTickets").doc("ticket_1").update({
      status: "resolved",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Driver operational gate stand lock: gate_2 + coordinates atomic update succeeds", async () => {
  const DRIVER_UID = "gate_driver_uid_1";
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const driverRef = driverDb.collection("drivers").doc(DRIVER_UID);

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.doc(`users/${DRIVER_UID}/driverApplications/current`).set({
      userId: DRIVER_UID,
      status: "approved",
    });
    await adminDb.doc(`drivers/${DRIVER_UID}`).set({
      id: DRIVER_UID,
      userId: DRIVER_UID,
      status: "available",
      verificationStatus: "approved",
      currentGateId: null,
      lat: 29.97,
      lng: 31.0,
      heading: 0.0,
      locationUpdatedAt: Date.now(),
      updatedAt: Date.now(),
    });
  });

  await assertSucceeds(
    driverRef.update({
      currentGateId: "gate_2",
      lat: 29.9718,
      lng: 31.0468,
      heading: 0.0,
      locationUpdatedAt: Date.now(),
      updatedAt: Date.now(),
    })
  );

  await assertFails(
    driverRef.update({
      currentGateId: "gate_99",
      updatedAt: Date.now(),
    })
  );
});

test("Active ride real-time chat messages: rider and assigned driver allowed while active, denied after completed", async () => {
  const RIDER_UID = "chat_rider_1";
  const DRIVER_UID = "chat_driver_1";
  const OUTSIDER_UID = "chat_outsider_1";
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID, { driver: true, driverId: DRIVER_UID }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.doc(`drivers/${DRIVER_UID}`).set({
      id: DRIVER_UID,
      userId: DRIVER_UID,
      status: "busy",
      verificationStatus: "approved",
    });
    await adminDb.doc(`users/${RIDER_UID}/rides/ride_chat_1`).set({
      userId: RIDER_UID,
      driverId: DRIVER_UID,
      status: "assigned",
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 1000),
    });
  });

  const riderMsgRef = riderDb.doc(`users/${RIDER_UID}/rides/ride_chat_1/messages/msg_1`);
  await assertSucceeds(
    riderMsgRef.set({
      id: "msg_1",
      rideId: "ride_chat_1",
      senderId: RIDER_UID,
      senderRole: "passenger",
      senderName: "سارة",
      text: "أنا في انتظارك عند العمارة",
      createdAt: FieldValue.serverTimestamp(),
    })
  );

  const driverMsgRef = driverDb.doc(`users/${RIDER_UID}/rides/ride_chat_1/messages/msg_2`);
  await assertSucceeds(
    driverMsgRef.set({
      id: "msg_2",
      rideId: "ride_chat_1",
      senderId: DRIVER_UID,
      senderRole: "driver",
      senderName: "كابتن يوسف",
      text: "أنا وصلت",
      createdAt: FieldValue.serverTimestamp(),
    })
  );

  await assertFails(
    outsiderDb.doc(`users/${RIDER_UID}/rides/ride_chat_1/messages/msg_3`).set({
      id: "msg_3",
      rideId: "ride_chat_1",
      senderId: OUTSIDER_UID,
      senderRole: "passenger",
      senderName: "دخيل",
      text: "رسالة غير مصرح بها",
      createdAt: FieldValue.serverTimestamp(),
    })
  );
  await assertFails(riderMsgRef.update({ text: "معدل" }));

  // Complete ride and verify messages cannot be added after completion
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().doc(`users/${RIDER_UID}/rides/ride_chat_1`).update({ status: "completed" });
  });
  await assertFails(
    riderDb.doc(`users/${RIDER_UID}/rides/ride_chat_1/messages/msg_4`).set({
      id: "msg_4",
      rideId: "ride_chat_1",
      senderId: RIDER_UID,
      senderRole: "passenger",
      senderName: "سارة",
      text: "بعد الانتهاء",
      createdAt: FieldValue.serverTimestamp(),
    })
  );
});

test("Post-ride immutable ratings: 5-star succeeds, 1-2 star requires reason, immutable once submitted", async () => {
  const RIDER_UID = "rating_rider_1";
  const DRIVER_UID = "rating_driver_1";
  const OTHER_UID = "rating_other_1";
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb.doc(`users/${DRIVER_UID}/driverApplications/current`).set({
      userId: DRIVER_UID,
      status: "approved",
    });
    await adminDb.doc(`users/${RIDER_UID}/rides/ride_rate_ok`).set({
      userId: RIDER_UID,
      driverId: DRIVER_UID,
      status: "completed",
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 1000),
    });
    await adminDb.doc(`users/${RIDER_UID}/rides/ride_rate_low`).set({
      userId: RIDER_UID,
      driverId: DRIVER_UID,
      status: "completed",
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 1000),
    });
  });

  // Low rating (1 star) without reason must fail
  await assertFails(
    riderDb.collection("ride_ratings").doc("ride_rate_low").set({
      id: "ride_rate_low",
      rideId: "ride_rate_low",
      residentId: RIDER_UID,
      residentName: "سارة",
      driverId: DRIVER_UID,
      driverName: "كابتن يوسف",
      carNumber: "12",
      pickupName: "بوابة 2",
      destinationName: "مول مصر",
      stars: 1,
      comment: "",
      lowRatingReason: "",
      createdAt: FieldValue.serverTimestamp(),
    })
  );

  // Low rating (2 stars) WITH reason succeeds
  await assertSucceeds(
    riderDb.collection("ride_ratings").doc("ride_rate_low").set({
      id: "ride_rate_low",
      rideId: "ride_rate_low",
      residentId: RIDER_UID,
      residentName: "سارة",
      driverId: DRIVER_UID,
      driverName: "كابتن يوسف",
      carNumber: "12",
      pickupName: "بوابة 2",
      destinationName: "مول مصر",
      stars: 2,
      comment: "",
      lowRatingReason: "تأخر في نقطة الالتقاء",
      createdAt: FieldValue.serverTimestamp(),
    })
  );

  // 5-star rating succeeds
  await assertSucceeds(
    riderDb.collection("ride_ratings").doc("ride_rate_ok").set({
      id: "ride_rate_ok",
      rideId: "ride_rate_ok",
      residentId: RIDER_UID,
      residentName: "سارة",
      driverId: DRIVER_UID,
      driverName: "كابتن يوسف",
      carNumber: "12",
      pickupName: "بوابة 2",
      destinationName: "مول مصر",
      stars: 5,
      comment: "رحلة ممتازة",
      lowRatingReason: "",
      createdAt: FieldValue.serverTimestamp(),
    })
  );

  // Driver can read their rating, outsider cannot, and updates/deletes are blocked
  await assertSucceeds(driverDb.collection("ride_ratings").doc("ride_rate_ok").get());
  await assertFails(otherDb.collection("ride_ratings").doc("ride_rate_ok").get());
  await assertFails(riderDb.collection("ride_ratings").doc("ride_rate_ok").update({ stars: 1 }));
});

test("Driver vehicles: driver submits for review, admin lists collectionGroup & approves, offline driver switches activeVehicleId", async () => {
  const DRIVER_UID = "veh_driver_1";
  const ADMIN_EMAIL = "yooooosef.tv@gmail.com";
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid_1", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.doc(`users/${DRIVER_UID}/driverApplications/current`).set({
      userId: DRIVER_UID,
      status: "approved",
    });
    await db.doc(`drivers/${DRIVER_UID}`).set({
      id: DRIVER_UID,
      userId: DRIVER_UID,
      fullName: "كابتن مينا",
      phoneNumber: "01055554444",
      company: "elfayomy",
      carNumber: "101",
      plateNumber: "ف ي م 101",
      vehicleModel: "سوزوكي",
      vehicleColor: "أزرق",
      status: "offline",
      lat: 29.97,
      lng: 31.0,
      heading: 0.0,
      shiftId: "shift_06",
      verificationStatus: "approved",
      updatedAt: Date.now(),
    });
  });

  const veh1Ref = driverDb.collection("drivers").doc(DRIVER_UID).collection("vehicles").doc("veh_1");
  await assertSucceeds(
    veh1Ref.set({
      driverId: DRIVER_UID,
      driverName: "كابتن مينا",
      driverPhone: "01055554444",
      vehicleModel: "سوزوكي إسبريسو",
      vehicleColor: "أزرق",
      carNumber: "DL-102",
      plateNumber: "ف ي م 2048",
      frontPhotoUrl: "https://res.cloudinary.com/pqmibwen/image/upload/v1/driver_vehicles/front.jpg",
      rearPhotoUrl: "https://res.cloudinary.com/pqmibwen/image/upload/v1/driver_vehicles/rear.jpg",
      leftPhotoUrl: "https://res.cloudinary.com/pqmibwen/image/upload/v1/driver_vehicles/left.jpg",
      rightPhotoUrl: "https://res.cloudinary.com/pqmibwen/image/upload/v1/driver_vehicles/right.jpg",
      interiorPhotoUrl: "https://res.cloudinary.com/pqmibwen/image/upload/v1/driver_vehicles/interior.jpg",
      status: "pending_review",
      isLegacy: false,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    })
  );

  // Driver cannot self-approve vehicle
  await assertFails(
    driverDb.collection("drivers").doc(DRIVER_UID).collection("vehicles").doc("veh_hack").set({
      driverId: DRIVER_UID,
      vehicleModel: "سوزوكي",
      vehicleColor: "أزرق",
      carNumber: "DL-999",
      plateNumber: "ف ي م 9999",
      frontPhotoUrl: "https://res.cloudinary.com/pqmibwen/image/upload/v1/f.jpg",
      rearPhotoUrl: "https://res.cloudinary.com/pqmibwen/image/upload/v1/r.jpg",
      leftPhotoUrl: "https://res.cloudinary.com/pqmibwen/image/upload/v1/l.jpg",
      rightPhotoUrl: "https://res.cloudinary.com/pqmibwen/image/upload/v1/ri.jpg",
      interiorPhotoUrl: "https://res.cloudinary.com/pqmibwen/image/upload/v1/i.jpg",
      status: "approved",
      isLegacy: false,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    })
  );

  // Admin can query collectionGroup("vehicles") and approve
  await assertSucceeds(
    adminDb.collectionGroup("vehicles").where("status", "in", ["pending_review", "removal_requested"]).get()
  );
  await assertSucceeds(
    adminDb.collection("drivers").doc(DRIVER_UID).collection("vehicles").doc("veh_1").update({
      status: "approved",
      rejectionReason: null,
      updatedAt: FieldValue.serverTimestamp(),
    })
  );

  // Offline approved driver can switch activeVehicleId to approved veh_1
  await assertSucceeds(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      activeVehicleId: "veh_1",
      carNumber: "DL-102",
      plateNumber: "ف ي م 2048",
      vehicleModel: "سوزوكي إسبريسو",
      vehicleColor: "أزرق",
      updatedAt: Date.now(),
    })
  );

  // Online driver cannot switch activeVehicleId to another approved vehicle
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().doc(`drivers/${DRIVER_UID}/vehicles/veh_2`).set({
      driverId: DRIVER_UID,
      vehicleModel: "سوزوكي إسبريسو",
      vehicleColor: "رمادي",
      carNumber: "DL-103",
      plateNumber: "ف ي م 3099",
      status: "approved",
      isLegacy: false,
    });
  });
  await assertSucceeds(driverDb.collection("drivers").doc(DRIVER_UID).update({ status: "available", updatedAt: Date.now() }));
  await assertFails(
    driverDb.collection("drivers").doc(DRIVER_UID).update({
      activeVehicleId: "veh_2",
      carNumber: "DL-103",
      plateNumber: "ف ي م 3099",
      vehicleModel: "سوزوكي إسبريسو",
      vehicleColor: "رمادي",
      updatedAt: Date.now(),
    })
  );
});

test("Admin can delete admin_safety_recordings while regular users and drivers cannot", async () => {
  const ADMIN_EMAIL = "yooooosef.tv@gmail.com";
  const adminDb = testEnv.authenticatedContext("admin_purge_1", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const userDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.doc("admin_safety_recordings/rec_1").set({
      id: "rec_1",
      userId: ALICE_UID,
      rideId: "",
      storageUrl: "https://res.cloudinary.com/pqmibwen/video/upload/v1/rec_1.m4a",
      status: "uploaded",
      durationSec: 120,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    });
  });

  await assertFails(userDb.doc("admin_safety_recordings/rec_1").delete());
  await assertSucceeds(adminDb.doc("admin_safety_recordings/rec_1").delete());
});

test("Single-device email lock enforces first device until Admin unlocks", async () => {
  const USER_UID = "lock_user_1";
  const ADMIN_EMAIL = "yooooosef.tv@gmail.com";
  const email = "rider.lock@example.com";
  const emailHash = require("crypto").createHash("sha256").update(email).digest("hex");
  const userDb = testEnv.authenticatedContext(USER_UID, { email, email_verified: true }).firestore();
  const otherDb = testEnv.authenticatedContext(BOB_UID, { email, email_verified: true }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_lock_1", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    userDb.doc(`users/${USER_UID}`).set({
      userId: USER_UID,
      displayName: "أحمد",
      email,
      phoneNumber: "",
      phoneVerified: false,
      city: "دريم لاند",
      boundDeviceId: "device-uuid-111111",
      boundDeviceLabel: "Pixel 8",
      boundDeviceEmail: email,
      boundAt: Date.now(),
      lastLoginMethod: "google",
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    })
  );

  await assertSucceeds(
    userDb.doc(`email_device_locks/${emailHash}`).set({
      emailHash,
      email,
      ownerUid: USER_UID,
      boundDeviceId: "device-uuid-111111",
      boundDeviceLabel: "Pixel 8",
      boundAt: Date.now(),
      updatedAt: Date.now(),
    })
  );

  // User cannot overwrite existing boundDeviceId on /users/{uid} or /email_device_locks/{emailHash}
  await assertFails(
    userDb.doc(`users/${USER_UID}`).update({
      boundDeviceId: "device-uuid-222222",
      updatedAt: FieldValue.serverTimestamp(),
    })
  );
  await assertFails(
    otherDb.doc(`email_device_locks/${emailHash}`).update({
      ownerUid: BOB_UID,
      boundDeviceId: "device-uuid-222222",
      boundDeviceLabel: "Galaxy S24",
      boundAt: Date.now(),
      updatedAt: Date.now(),
    })
  );

  // Admin can unlock both /users/{uid} and /email_device_locks/{emailHash}
  await assertSucceeds(
    adminDb.doc(`users/${USER_UID}`).update({
      boundDeviceId: null,
      boundDeviceLabel: null,
      boundDeviceEmail: null,
      boundAt: null,
      updatedAt: FieldValue.serverTimestamp(),
    })
  );
  await assertSucceeds(
    adminDb.doc(`email_device_locks/${emailHash}`).update({
      boundDeviceId: null,
      boundDeviceLabel: null,
      boundAt: null,
      updatedAt: Date.now(),
    })
  );

  // After unlock, another device / UID can bind the email
  await assertSucceeds(
    otherDb.doc(`email_device_locks/${emailHash}`).update({
      ownerUid: BOB_UID,
      boundDeviceId: "device-uuid-222222",
      boundDeviceLabel: "Galaxy S24",
      boundAt: Date.now(),
      updatedAt: Date.now(),
    })
  );
});

test("Approved driver operational online heartbeat updates status, coordinates, locationUpdatedAt, and public_drivers", async () => {
  const DRIVER_UID = "op_driver_1";
  const driverDb = testEnv.authenticatedContext(DRIVER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.doc(`users/${DRIVER_UID}/driverApplications/current`).set({
      userId: DRIVER_UID,
      status: "approved",
    });
    await db.doc(`drivers/${DRIVER_UID}`).set({
      id: DRIVER_UID,
      userId: DRIVER_UID,
      fullName: "كابتن طارق",
      phoneNumber: "01012345678",
      company: "elfayomy",
      carNumber: "44",
      plateNumber: "ط ي ر 44",
      vehicleModel: "سوزوكي إسبريسو",
      vehicleColor: "أزرق",
      activeVehicleId: "legacy_primary",
      status: "offline",
      lat: 29.9718,
      lng: 31.0468,
      heading: 0.0,
      shiftId: "shift_06",
      verificationStatus: "approved",
      updatedAt: Date.now(),
    });
    await db.doc(`drivers/${DRIVER_UID}/vehicles/legacy_primary`).set({
      driverId: DRIVER_UID,
      vehicleModel: "سوزوكي إسبريسو",
      vehicleColor: "أزرق",
      carNumber: "44",
      plateNumber: "ط ي ر 44",
      status: "approved",
      isLegacy: true,
    });
  });

  const now = Date.now();
  await assertSucceeds(
    driverDb.doc(`drivers/${DRIVER_UID}`).update({
      status: "available",
      currentGateId: "gate_2",
      lat: 29.9718,
      lng: 31.0468,
      heading: 0.0,
      locationUpdatedAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    driverDb.doc(`public_drivers/${DRIVER_UID}`).set({
      id: DRIVER_UID,
      fullName: "كابتن طارق",
      company: "elfayomy",
      carNumber: "44",
      plateNumber: "ط ي ر 44",
      vehicleModel: "سوزوكي إسبريسو",
      vehicleColor: "أزرق",
      activeVehicleId: "legacy_primary",
      status: "available",
      lat: 29.9718,
      lng: 31.0468,
      heading: 0.0,
      currentGateId: "gate_2",
      onboardPassengerCount: 0,
      verificationStatus: "approved",
      rating: 5.0,
      totalTrips: 0,
      locationUpdatedAt: now,
      updatedAt: now,
    })
  );
});

test("Chat read receipts, typing indicators, summary access, and FCM token ownership rules", async () => {
  const RIDER_UID = "chat2_rider_1";
  const DRIVER_UID = "chat2_driver_1";
  const OUTSIDER_UID = "chat2_outsider_1";
  const riderDb = testEnv.authenticatedContext(RIDER_UID).firestore();
  const driverDb = testEnv.authenticatedContext(DRIVER_UID, { driver: true, driverId: DRIVER_UID }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.doc(`drivers/${DRIVER_UID}`).set({
      id: DRIVER_UID,
      userId: DRIVER_UID,
      status: "busy",
      verificationStatus: "approved",
    });
    await db.doc(`users/${RIDER_UID}/rides/ride_chat_2`).set({
      userId: RIDER_UID,
      driverId: DRIVER_UID,
      status: "in_progress",
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 1000),
    });
  });

  // Rider creates enriched message with status + messageType + clientMsgId
  const msgRef = riderDb.doc(`users/${RIDER_UID}/rides/ride_chat_2/messages/msg_r1`);
  await assertSucceeds(
    msgRef.set({
      id: "msg_r1",
      rideId: "ride_chat_2",
      senderId: RIDER_UID,
      receiverId: DRIVER_UID,
      senderRole: "passenger",
      senderName: "أحمد",
      text: "في الطريق للبوابة",
      messageType: "text",
      status: "sent",
      clientMsgId: "client_r1",
      createdAt: FieldValue.serverTimestamp(),
    })
  );

  // Driver can mark delivered/read without altering message text
  await assertSucceeds(
    driverDb.doc(`users/${RIDER_UID}/rides/ride_chat_2/messages/msg_r1`).update({
      status: "read",
      deliveredAt: FieldValue.serverTimestamp(),
      readAt: FieldValue.serverTimestamp(),
    })
  );

  // Driver cannot alter message text or senderId
  await assertFails(
    driverDb.doc(`users/${RIDER_UID}/rides/ride_chat_2/messages/msg_r1`).update({
      text: "نص مزور",
    })
  );

  // Typing indicator: participant can only write their own UID
  await assertSucceeds(
    driverDb.doc(`users/${RIDER_UID}/rides/ride_chat_2/typing/${DRIVER_UID}`).set({
      userId: DRIVER_UID,
      userRole: "driver",
      isTyping: true,
      lastTypingAt: FieldValue.serverTimestamp(),
    })
  );
  await assertFails(
    driverDb.doc(`users/${RIDER_UID}/rides/ride_chat_2/typing/${RIDER_UID}`).set({
      userId: RIDER_UID,
      userRole: "passenger",
      isTyping: true,
      lastTypingAt: FieldValue.serverTimestamp(),
    })
  );
  await assertFails(
    outsiderDb.doc(`users/${RIDER_UID}/rides/ride_chat_2/typing/${DRIVER_UID}`).get()
  );

  // FCM tokens are strictly owner-only
  const tokenVal = "fcm_token_example_1234567890_abcdef";
  await assertSucceeds(
    riderDb.doc(`users/${RIDER_UID}/fcmTokens/tok_1`).set({
      token: tokenVal,
      platform: "android",
      deviceId: "dev_12345678",
      updatedAt: FieldValue.serverTimestamp(),
    })
  );
  await assertFails(
    outsiderDb.doc(`users/${RIDER_UID}/fcmTokens/tok_1`).get()
  );
  await assertFails(
    outsiderDb.doc(`users/${RIDER_UID}/fcmTokens/tok_2`).set({
      token: tokenVal,
      platform: "android",
      updatedAt: FieldValue.serverTimestamp(),
    })
  );

  // Completed ride blocks typing writes, while allowing historical message read
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().doc(`users/${RIDER_UID}/rides/ride_chat_2`).update({ status: "completed" });
  });
  await assertSucceeds(
    driverDb.doc(`users/${RIDER_UID}/rides/ride_chat_2/messages/msg_r1`).get()
  );
  await assertFails(
    driverDb.doc(`users/${RIDER_UID}/rides/ride_chat_2/typing/${DRIVER_UID}`).set({
      userId: DRIVER_UID,
      userRole: "driver",
      isTyping: true,
      lastTypingAt: FieldValue.serverTimestamp(),
    })
  );
});




