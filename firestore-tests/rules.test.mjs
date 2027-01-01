// Firestore security rules tests. Run with `npm run test:rules`, which starts the Firestore
// emulator for the demo project and runs this file against it.
import { after, before, beforeEach, describe, it } from 'node:test';
import { readFileSync } from 'node:fs';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import {
  Timestamp,
  collection,
  deleteDoc,
  deleteField,
  doc,
  getDoc,
  getDocs,
  query,
  setDoc,
  setLogLevel,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';

const SARAH = 'sarah';
const MIKE = 'mike';
const STRANGER = 'stranger';
const HOUSEHOLD_ID = 'home';
const OTHER_HOUSEHOLD_ID = 'cabin';
const VALID_CODE = 'K7P29X';
const MINUTE_MS = 60 * 1000;

let testEnv;

// Denied writes are the point of many tests, so the SDK's warning for each one is just noise.
setLogLevel('silent');

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: 'demo-sweephearts',
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
  });
});

after(async () => {
  await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

function dbAs(userId) {
  return testEnv.authenticatedContext(userId).firestore();
}

function unauthenticatedDb() {
  return testEnv.unauthenticatedContext().firestore();
}

function memberEntry(name, extra = {}) {
  return { name, joinedAt: Timestamp.now(), ...extra };
}

function householdData(members, extra = {}) {
  const [creatorId] = Object.keys(members);
  return {
    name: 'Home',
    members: Object.fromEntries(Object.entries(members).map(([id, name]) => [id, memberEntry(name)])),
    createdAt: Timestamp.now(),
    createdBy: creatorId,
    shoppingTrip: null,
    ...extra,
  };
}

function minutesFromNow(minutes) {
  return Timestamp.fromMillis(Date.now() + minutes * MINUTE_MS);
}

// Writes documents as an administrator would, bypassing the rules, so each test starts from a
// known state.
async function seed(documents) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    for (const [path, data] of Object.entries(documents)) {
      await setDoc(doc(db, path), data);
    }
  });
}

describe('signed-out access', () => {
  it('denies reading a household', async () => {
    await seed({ [`households/${HOUSEHOLD_ID}`]: householdData({ [SARAH]: 'Sarah' }) });
    await assertFails(getDoc(doc(unauthenticatedDb(), `households/${HOUSEHOLD_ID}`)));
  });

  it('denies reading a user document', async () => {
    await seed({ [`users/${SARAH}`]: { name: 'Sarah' } });
    await assertFails(getDoc(doc(unauthenticatedDb(), `users/${SARAH}`)));
  });

  it('denies getting an invite', async () => {
    await seed({
      [`invites/${VALID_CODE}`]: { householdId: HOUSEHOLD_ID, createdBy: SARAH, expiresAt: minutesFromNow(5) },
    });
    await assertFails(getDoc(doc(unauthenticatedDb(), `invites/${VALID_CODE}`)));
  });
});

describe('users/{uid}', () => {
  it('lets a user read and write their own document', async () => {
    const db = dbAs(SARAH);
    await assertSucceeds(setDoc(doc(db, `users/${SARAH}`), { name: 'Sarah', householdIds: [] }));
    await assertSucceeds(getDoc(doc(db, `users/${SARAH}`)));
  });

  it("denies reading or writing someone else's document", async () => {
    await seed({ [`users/${MIKE}`]: { name: 'Mike' } });
    const db = dbAs(SARAH);
    await assertFails(getDoc(doc(db, `users/${MIKE}`)));
    await assertFails(setDoc(doc(db, `users/${MIKE}`), { name: 'Not Mike' }));
  });
});

describe('households: read', () => {
  beforeEach(async () => {
    await seed({ [`households/${HOUSEHOLD_ID}`]: householdData({ [SARAH]: 'Sarah' }) });
  });

  it('lets a member read the household', async () => {
    await assertSucceeds(getDoc(doc(dbAs(SARAH), `households/${HOUSEHOLD_ID}`)));
  });

  it('denies a non-member', async () => {
    await assertFails(getDoc(doc(dbAs(STRANGER), `households/${HOUSEHOLD_ID}`)));
  });
});

describe('households: create', () => {
  it('allows a household whose only member is the caller', async () => {
    await assertSucceeds(
      setDoc(doc(dbAs(SARAH), `households/${HOUSEHOLD_ID}`), householdData({ [SARAH]: 'Sarah' })),
    );
  });

  it('denies a household that includes someone else', async () => {
    await assertFails(
      setDoc(
        doc(dbAs(SARAH), `households/${HOUSEHOLD_ID}`),
        householdData({ [SARAH]: 'Sarah', [MIKE]: 'Mike' }),
      ),
    );
  });

  it("denies a household that doesn't include the caller", async () => {
    await assertFails(
      setDoc(doc(dbAs(SARAH), `households/${HOUSEHOLD_ID}`), householdData({ [MIKE]: 'Mike' })),
    );
  });

  it("denies a creator entry with an invite code", async () => {
    const data = householdData({ [SARAH]: 'Sarah' });
    data.members[SARAH].inviteCode = VALID_CODE;
    await assertFails(setDoc(doc(dbAs(SARAH), `households/${HOUSEHOLD_ID}`), data));
  });

  it('denies an empty or overlong name', async () => {
    const db = dbAs(SARAH);
    await assertFails(setDoc(doc(db, 'households/a'), householdData({ [SARAH]: 'Sarah' }, { name: '' })));
    await assertFails(
      setDoc(doc(db, 'households/b'), householdData({ [SARAH]: 'Sarah' }, { name: 'x'.repeat(41) })),
    );
  });

  it('denies starting with a shopping trip already set', async () => {
    const trip = { byUid: SARAH, byName: 'Sarah', startedAt: Timestamp.now() };
    await assertFails(
      setDoc(
        doc(dbAs(SARAH), `households/${HOUSEHOLD_ID}`),
        householdData({ [SARAH]: 'Sarah' }, { shoppingTrip: trip }),
      ),
    );
  });
});

describe('households: updates by a member', () => {
  const householdPath = `households/${HOUSEHOLD_ID}`;

  beforeEach(async () => {
    await seed({ [householdPath]: householdData({ [SARAH]: 'Sarah', [MIKE]: 'Mike' }) });
  });

  it('allows renaming the household', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(SARAH), householdPath), { name: 'The Smiths' }));
  });

  it('denies renaming it to an invalid name', async () => {
    await assertFails(updateDoc(doc(dbAs(SARAH), householdPath), { name: '' }));
  });

  it('allows changing your own member entry', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(SARAH), householdPath), { [`members.${SARAH}.name`]: 'Sare' }));
  });

  it('allows leaving by removing your own entry', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(SARAH), householdPath), { [`members.${SARAH}`]: deleteField() }));
  });

  it("denies changing another member's entry", async () => {
    await assertFails(updateDoc(doc(dbAs(SARAH), householdPath), { [`members.${MIKE}.name`]: 'Michael' }));
  });

  it('denies removing another member', async () => {
    await assertFails(updateDoc(doc(dbAs(SARAH), householdPath), { [`members.${MIKE}`]: deleteField() }));
  });

  it('denies adding someone else as a member', async () => {
    await assertFails(
      updateDoc(doc(dbAs(SARAH), householdPath), { [`members.${STRANGER}`]: memberEntry('Stranger') }),
    );
  });

  it('denies changing other fields', async () => {
    await assertFails(updateDoc(doc(dbAs(SARAH), householdPath), { createdBy: MIKE }));
  });

  it('allows starting a shopping trip as yourself', async () => {
    const trip = { byUid: SARAH, byName: 'Sarah', startedAt: Timestamp.now() };
    await assertSucceeds(updateDoc(doc(dbAs(SARAH), householdPath), { shoppingTrip: trip }));
  });

  it('denies a shopping trip naming someone else as the shopper', async () => {
    const trip = { byUid: MIKE, byName: 'Mike', startedAt: Timestamp.now() };
    await assertFails(updateDoc(doc(dbAs(SARAH), householdPath), { shoppingTrip: trip }));
  });

  it("allows taking over someone else's trip and ending a trip", async () => {
    await seed({
      [householdPath]: householdData(
        { [SARAH]: 'Sarah', [MIKE]: 'Mike' },
        { shoppingTrip: { byUid: MIKE, byName: 'Mike', startedAt: Timestamp.now() } },
      ),
    });
    const db = dbAs(SARAH);
    const takeOver = { byUid: SARAH, byName: 'Sarah', startedAt: Timestamp.now() };
    await assertSucceeds(updateDoc(doc(db, householdPath), { shoppingTrip: takeOver }));
    await assertSucceeds(updateDoc(doc(db, householdPath), { shoppingTrip: null }));
  });

  it("allows renaming the household while someone else's trip is active", async () => {
    await seed({
      [householdPath]: householdData(
        { [SARAH]: 'Sarah', [MIKE]: 'Mike' },
        { shoppingTrip: { byUid: MIKE, byName: 'Mike', startedAt: Timestamp.now() } },
      ),
    });
    await assertSucceeds(updateDoc(doc(dbAs(SARAH), householdPath), { name: 'Renamed' }));
  });
});

describe('households: joining with an invite', () => {
  const householdPath = `households/${HOUSEHOLD_ID}`;

  function joinAs(userId, inviteCode) {
    return updateDoc(doc(dbAs(userId), householdPath), {
      [`members.${userId}`]: memberEntry('New person', { inviteCode }),
    });
  }

  beforeEach(async () => {
    await seed({
      [householdPath]: householdData({ [SARAH]: 'Sarah' }),
      [`households/${OTHER_HOUSEHOLD_ID}`]: householdData({ [MIKE]: 'Mike' }),
      [`invites/${VALID_CODE}`]: { householdId: HOUSEHOLD_ID, createdBy: SARAH, expiresAt: minutesFromNow(5) },
      'invites/EXP1RD': { householdId: HOUSEHOLD_ID, createdBy: SARAH, expiresAt: minutesFromNow(-1) },
      'invites/CABN22': { householdId: OTHER_HOUSEHOLD_ID, createdBy: MIKE, expiresAt: minutesFromNow(5) },
    });
  });

  it('allows joining with a valid invite for this household', async () => {
    await assertSucceeds(joinAs(STRANGER, VALID_CODE));
  });

  it('denies an expired invite', async () => {
    await assertFails(joinAs(STRANGER, 'EXP1RD'));
  });

  it("denies an invite for a different household", async () => {
    await assertFails(joinAs(STRANGER, 'CABN22'));
  });

  it("denies a code that doesn't exist", async () => {
    await assertFails(joinAs(STRANGER, 'ZZZZZZ'));
  });

  it('denies joining without an invite code', async () => {
    await assertFails(
      updateDoc(doc(dbAs(STRANGER), householdPath), { [`members.${STRANGER}`]: memberEntry('New person') }),
    );
  });

  it('denies adding someone other than yourself', async () => {
    await assertFails(
      updateDoc(doc(dbAs(STRANGER), householdPath), {
        [`members.${MIKE}`]: memberEntry('Mike', { inviteCode: VALID_CODE }),
      }),
    );
  });

  it('denies changing anything else while joining', async () => {
    await assertFails(
      updateDoc(doc(dbAs(STRANGER), householdPath), {
        [`members.${STRANGER}`]: memberEntry('New person', { inviteCode: VALID_CODE }),
        name: 'Taken over',
      }),
    );
  });
});

describe('households: delete', () => {
  it('allows the only member to delete the household', async () => {
    await seed({ [`households/${HOUSEHOLD_ID}`]: householdData({ [SARAH]: 'Sarah' }) });
    await assertSucceeds(deleteDoc(doc(dbAs(SARAH), `households/${HOUSEHOLD_ID}`)));
  });

  it('denies deleting while other members remain', async () => {
    await seed({ [`households/${HOUSEHOLD_ID}`]: householdData({ [SARAH]: 'Sarah', [MIKE]: 'Mike' }) });
    await assertFails(deleteDoc(doc(dbAs(SARAH), `households/${HOUSEHOLD_ID}`)));
  });

  it('denies a non-member', async () => {
    await seed({ [`households/${HOUSEHOLD_ID}`]: householdData({ [SARAH]: 'Sarah' }) });
    await assertFails(deleteDoc(doc(dbAs(STRANGER), `households/${HOUSEHOLD_ID}`)));
  });

  it('allows deleting a household that is already gone, as a retried delete does', async () => {
    await assertSucceeds(deleteDoc(doc(dbAs(SARAH), `households/${HOUSEHOLD_ID}`)));
  });

  it('denies a signed-out caller even when the household is gone', async () => {
    await assertFails(deleteDoc(doc(testEnv.unauthenticatedContext().firestore(), `households/${HOUSEHOLD_ID}`)));
  });
});

function finishedTrip() {
  return { boughtOn: '2027-03-06', items: [{ name: 'Milk', storeName: null }], totalCents: 1000, byUid: SARAH, byName: 'Sarah' };
}

describe('household subcollections', () => {
  const chorePath = `households/${HOUSEHOLD_ID}/chores/dishes`;
  const historyPath = `${chorePath}/history/entry1`;
  const tripPath = `households/${HOUSEHOLD_ID}/shoppingTrips/trip1`;

  beforeEach(async () => {
    await seed({ [`households/${HOUSEHOLD_ID}`]: householdData({ [SARAH]: 'Sarah' }) });
  });

  it('lets a member read and write chores and their history', async () => {
    const db = dbAs(SARAH);
    await assertSucceeds(setDoc(doc(db, chorePath), { name: 'Dishes' }));
    await assertSucceeds(setDoc(doc(db, historyPath), { type: 'completed' }));
    await assertSucceeds(getDoc(doc(db, historyPath)));
    await assertSucceeds(getDocs(collection(db, `households/${HOUSEHOLD_ID}/chores`)));
    await assertSucceeds(deleteDoc(doc(db, historyPath)));
  });

  it('lets a member finish a shopping trip, recording it in the same write', async () => {
    const db = dbAs(SARAH);
    await seed({
      [`households/${HOUSEHOLD_ID}`]: householdData({ [SARAH]: 'Sarah' }, { shoppingTrip: { byUid: SARAH, byName: 'Sarah', startedAt: Timestamp.now() } }),
      [`households/${HOUSEHOLD_ID}/shoppingItems/milk`]: { name: 'Milk', checked: true },
    });
    const batch = writeBatch(db);
    batch.delete(doc(db, `households/${HOUSEHOLD_ID}/shoppingItems/milk`));
    batch.update(doc(db, `households/${HOUSEHOLD_ID}`), { shoppingTrip: null });
    batch.set(doc(db, tripPath), finishedTrip());
    await assertSucceeds(batch.commit());
    await assertSucceeds(getDocs(collection(db, `households/${HOUSEHOLD_ID}/shoppingTrips`)));
    await assertSucceeds(deleteDoc(doc(db, tripPath)));
  });

  it('denies a non-member reading or writing finished shopping trips', async () => {
    await seed({ [tripPath]: finishedTrip() });
    for (const db of [dbAs(STRANGER), unauthenticatedDb()]) {
      await assertFails(getDoc(doc(db, tripPath)));
      await assertFails(getDocs(collection(db, `households/${HOUSEHOLD_ID}/shoppingTrips`)));
      await assertFails(setDoc(doc(db, `${tripPath}2`), finishedTrip()));
      await assertFails(deleteDoc(doc(db, tripPath)));
    }
  });

  it('denies a non-member at every depth', async () => {
    await seed({ [chorePath]: { name: 'Dishes' }, [historyPath]: { type: 'completed' } });
    const db = dbAs(STRANGER);
    await assertFails(getDoc(doc(db, chorePath)));
    await assertFails(setDoc(doc(db, chorePath), { name: 'Hijacked' }));
    await assertFails(getDoc(doc(db, historyPath)));
    await assertFails(getDocs(collection(db, `households/${HOUSEHOLD_ID}/chores`)));
  });

  it("doesn't let the subcollection rule grant writes to the household document", async () => {
    // A member may not add someone else, so this must still fail even though members may write
    // everything beneath the household.
    await assertFails(
      setDoc(doc(dbAs(SARAH), `households/${HOUSEHOLD_ID}`), householdData({ [SARAH]: 'Sarah', [MIKE]: 'Mike' })),
    );
  });
});

describe('invites', () => {
  beforeEach(async () => {
    await seed({
      [`households/${HOUSEHOLD_ID}`]: householdData({ [SARAH]: 'Sarah' }),
      [`invites/${VALID_CODE}`]: { householdId: HOUSEHOLD_ID, createdBy: SARAH, expiresAt: minutesFromNow(5) },
    });
  });

  function inviteData(extra = {}) {
    return { householdId: HOUSEHOLD_ID, createdBy: SARAH, expiresAt: minutesFromNow(10), ...extra };
  }

  it('lets a member create an invite for their household', async () => {
    await assertSucceeds(setDoc(doc(dbAs(SARAH), 'invites/ABC234'), inviteData()));
  });

  it('denies a non-member creating an invite for the household', async () => {
    await assertFails(setDoc(doc(dbAs(STRANGER), 'invites/ABC234'), inviteData({ createdBy: STRANGER })));
  });

  it('denies an invite that lasts too long or has already expired', async () => {
    const db = dbAs(SARAH);
    await assertFails(setDoc(doc(db, 'invites/ABC234'), inviteData({ expiresAt: minutesFromNow(15) })));
    await assertFails(setDoc(doc(db, 'invites/ABC235'), inviteData({ expiresAt: minutesFromNow(-1) })));
  });

  it('denies codes outside the allowed alphabet or length', async () => {
    const db = dbAs(SARAH);
    for (const badCode of ['ABC23O', 'ABC231', 'ABC23I', 'ABC23L', 'abc234', 'ABC2345', 'ABC23']) {
      await assertFails(setDoc(doc(db, `invites/${badCode}`), inviteData()));
    }
  });

  it('denies extra fields or a mismatched creator', async () => {
    const db = dbAs(SARAH);
    await assertFails(setDoc(doc(db, 'invites/ABC234'), inviteData({ note: 'hi' })));
    await assertFails(setDoc(doc(db, 'invites/ABC235'), inviteData({ createdBy: MIKE })));
  });

  it('lets any signed-in user get an invite by code', async () => {
    await assertSucceeds(getDoc(doc(dbAs(STRANGER), `invites/${VALID_CODE}`)));
  });

  it('denies listing invites', async () => {
    await assertFails(getDocs(collection(dbAs(SARAH), 'invites')));
  });

  it('denies updating an invite', async () => {
    await assertFails(updateDoc(doc(dbAs(SARAH), `invites/${VALID_CODE}`), { expiresAt: minutesFromNow(9) }));
  });

  it('lets members delete an invite, and denies everyone else', async () => {
    await assertFails(deleteDoc(doc(dbAs(STRANGER), `invites/${VALID_CODE}`)));
    await assertSucceeds(deleteDoc(doc(dbAs(SARAH), `invites/${VALID_CODE}`)));
  });
});

describe('kids mode', () => {
  const KID = 'kid';
  const SIBLING = 'sibling';
  const householdPath = `households/${HOUSEHOLD_ID}`;
  const choresPath = `${householdPath}/chores`;

  function familyHousehold(extra = {}) {
    return householdData({ [SARAH]: 'Sarah', [KID]: 'Kid', [SIBLING]: 'Sibling' }, { kids: [KID, SIBLING], ...extra });
  }

  function chore(assignedTo) {
    return { name: 'Feed the cat', assignedTo, schedule: { type: 'everyXDays', intervalDays: 1 }, dueDate: '2027-03-17', active: true };
  }

  beforeEach(async () => {
    await seed({
      [householdPath]: familyHousehold(),
      [`${choresPath}/cat`]: chore(KID),
      [`${choresPath}/dishes`]: chore(SIBLING),
      [`${choresPath}/trash`]: chore(null),
      [`${householdPath}/vacations/beach`]: { name: 'Beach', startDate: '2027-07-07', endDate: '2027-07-13' },
      [`${householdPath}/stores/costco`]: { name: 'Costco' },
      [`invites/${VALID_CODE}`]: { householdId: HOUSEHOLD_ID, createdBy: SARAH, expiresAt: minutesFromNow(5), role: 'kid' },
      'invites/ADULT2': { householdId: HOUSEHOLD_ID, createdBy: SARAH, expiresAt: minutesFromNow(5), role: 'parent' },
    });
  });

  it('lets a kid read the household and the chores assigned to them', async () => {
    await assertSucceeds(getDoc(doc(dbAs(KID), householdPath)));
    await assertSucceeds(getDoc(doc(dbAs(KID), `${choresPath}/cat`)));
  });

  it("denies a kid other people's chores, Anyone chores, and a list of every chore", async () => {
    await assertFails(getDoc(doc(dbAs(KID), `${choresPath}/dishes`)));
    await assertFails(getDoc(doc(dbAs(KID), `${choresPath}/trash`)));
    await assertFails(getDocs(collection(dbAs(KID), choresPath)));
  });

  it('lets a kid read vacations but nothing else under the household', async () => {
    await assertSucceeds(getDoc(doc(dbAs(KID), `${householdPath}/vacations/beach`)));
    await assertFails(getDoc(doc(dbAs(KID), `${householdPath}/stores/costco`)));
    await assertFails(setDoc(doc(dbAs(KID), `${householdPath}/vacations/ski`), { name: 'Ski' }));
  });

  it('denies a kid the finished shopping trips', async () => {
    const tripPath = `${householdPath}/shoppingTrips/trip1`;
    await seed({ [tripPath]: finishedTrip() });
    await assertFails(getDoc(doc(dbAs(KID), tripPath)));
    await assertFails(getDocs(collection(dbAs(KID), `${householdPath}/shoppingTrips`)));
    await assertFails(setDoc(doc(dbAs(KID), `${tripPath}2`), finishedTrip()));
    await assertFails(deleteDoc(doc(dbAs(KID), tripPath)));
  });

  it('denies a kid editing even their own chore while they stay', async () => {
    await assertFails(updateDoc(doc(dbAs(KID), `${choresPath}/cat`), { dueDate: '2027-03-20' }));
    await assertFails(updateDoc(doc(dbAs(KID), `${choresPath}/cat`), { assignedTo: null }));
  });

  it('lets a kid unassign their chores in the same batch that removes them', async () => {
    const db = dbAs(KID);
    const batch = writeBatch(db);
    batch.update(doc(db, householdPath), { [`members.${KID}`]: deleteField(), kids: [SIBLING] });
    batch.update(doc(db, `${choresPath}/cat`), { assignedTo: null });
    await assertSucceeds(batch.commit());
  });

  it('lets a kid rename themselves but not the household', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(KID), householdPath), { [`members.${KID}.name`]: 'Kiddo' }));
    await assertFails(updateDoc(doc(dbAs(KID), householdPath), { name: 'Kid house' }));
  });

  it('denies a kid starting a shopping trip', async () => {
    await assertFails(updateDoc(doc(dbAs(KID), householdPath), { shoppingTrip: { byUid: KID, byName: 'Kid', startedAt: Timestamp.now() } }));
  });

  it('never lets anyone change a role', async () => {
    await assertFails(updateDoc(doc(dbAs(KID), householdPath), { kids: [SIBLING] }));
    await assertFails(updateDoc(doc(dbAs(SARAH), householdPath), { kids: [KID, SIBLING, SARAH] }));
    await assertFails(updateDoc(doc(dbAs(SARAH), householdPath), { kids: [KID] }));
  });

  it('denies a kid creating an invite', async () => {
    const invite = { householdId: HOUSEHOLD_ID, createdBy: KID, expiresAt: minutesFromNow(10), role: 'kid' };
    await assertFails(setDoc(doc(dbAs(KID), 'invites/KDNVT2'), invite));
  });

  it('lets a parent create a kid invite but not an invite with any other role', async () => {
    const invite = (role) => ({ householdId: HOUSEHOLD_ID, createdBy: SARAH, expiresAt: minutesFromNow(10), role });
    await assertSucceeds(setDoc(doc(dbAs(SARAH), 'invites/KDNVT2'), invite('kid')));
    await assertFails(setDoc(doc(dbAs(SARAH), 'invites/KDNVT3'), invite('admin')));
  });

  it('joins with a kid invite only by joining the kids list', async () => {
    const joinAs = (userId, code, kids) => updateDoc(doc(dbAs(userId), householdPath), {
      [`members.${userId}`]: memberEntry('New kid', { inviteCode: code }),
      kids,
    });
    await assertFails(joinAs(STRANGER, VALID_CODE, [KID, SIBLING]));
    await assertSucceeds(joinAs(STRANGER, VALID_CODE, [KID, SIBLING, STRANGER]));
  });

  it("denies joining the kids list with an adult's invite", async () => {
    await assertFails(updateDoc(doc(dbAs(STRANGER), householdPath), {
      [`members.${STRANGER}`]: memberEntry('New person', { inviteCode: 'ADULT2' }),
      kids: [KID, SIBLING, STRANGER],
    }));
  });

  it('lets the only parent delete a household that still has kids', async () => {
    await assertSucceeds(deleteDoc(doc(dbAs(SARAH), householdPath)));
  });

  it('denies a kid deleting the household', async () => {
    await assertFails(deleteDoc(doc(dbAs(KID), householdPath)));
  });

  it('denies deleting while another parent remains', async () => {
    await seed({ [householdPath]: householdData({ [SARAH]: 'Sarah', [MIKE]: 'Mike', [KID]: 'Kid' }, { kids: [KID] }) });
    await assertFails(deleteDoc(doc(dbAs(SARAH), householdPath)));
  });

  it('denies creating a household that already lists kids', async () => {
    await assertFails(setDoc(doc(dbAs(MIKE), 'households/fresh'), householdData({ [MIKE]: 'Mike' }, { kids: [MIKE] })));
  });
});

describe('kids mode: sends and wallets', () => {
  const KID = 'kid';
  const SIBLING = 'sibling';
  const householdPath = `households/${HOUSEHOLD_ID}`;
  const submissionsPath = `${householdPath}/submissions`;

  function send(kidUid, choreId, extra = {}) {
    return {
      choreId, choreName: 'Feed the cat', kidUid, kidName: 'Kid', rewardCents: 150, doneOn: '2027-03-17',
      sentAt: Timestamp.now(), comment: null, status: 'pending', expiresAt: Timestamp.now(), ...extra,
    };
  }

  beforeEach(async () => {
    await seed({
      [householdPath]: householdData({ [SARAH]: 'Sarah', [KID]: 'Kid', [SIBLING]: 'Sibling' }, { kids: [KID, SIBLING] }),
      [`${householdPath}/chores/cat`]: { name: 'Feed the cat', assignedTo: KID },
      [`${householdPath}/chores/dishes`]: { name: 'Dishes', assignedTo: SIBLING },
      [`${submissionsPath}/mine`]: send(KID, 'cat'),
      [`${submissionsPath}/theirs`]: send(SIBLING, 'dishes', { kidName: 'Sibling' }),
      [`${householdPath}/wallets/${KID}`]: { balanceCents: 500 },
      [`${householdPath}/wallets/${KID}/entries/e1`]: { type: 'approved', deltaCents: 500 },
      [`${householdPath}/wallets/${SIBLING}`]: { balanceCents: 900 },
    });
  });

  it('lets a kid send their own chore as pending', async () => {
    await assertSucceeds(setDoc(doc(dbAs(KID), `${submissionsPath}/new`), send(KID, 'cat')));
  });

  it("denies a kid sending someone else's chore, sending as someone else, or sending it already approved", async () => {
    await assertFails(setDoc(doc(dbAs(KID), `${submissionsPath}/a`), send(KID, 'dishes')));
    await assertFails(setDoc(doc(dbAs(KID), `${submissionsPath}/b`), send(SIBLING, 'dishes')));
    await assertFails(setDoc(doc(dbAs(KID), `${submissionsPath}/c`), send(KID, 'cat', { status: 'approved' })));
  });

  it('denies a kid deciding or changing a send, even their own', async () => {
    await assertFails(updateDoc(doc(dbAs(KID), `${submissionsPath}/mine`), { status: 'approved' }));
    await assertFails(updateDoc(doc(dbAs(KID), `${submissionsPath}/mine`), { comment: 'edited' }));
  });

  it('lets a kid read only their own sends', async () => {
    await assertSucceeds(getDoc(doc(dbAs(KID), `${submissionsPath}/mine`)));
    await assertFails(getDoc(doc(dbAs(KID), `${submissionsPath}/theirs`)));
  });

  it('lets a parent decide a send', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(SARAH), `${submissionsPath}/mine`), { status: 'approved', decidedByUid: SARAH }));
  });

  it('lets a kid read only their own wallet and its entries, and never change it', async () => {
    await assertSucceeds(getDoc(doc(dbAs(KID), `${householdPath}/wallets/${KID}`)));
    await assertSucceeds(getDoc(doc(dbAs(KID), `${householdPath}/wallets/${KID}/entries/e1`)));
    await assertFails(getDoc(doc(dbAs(KID), `${householdPath}/wallets/${SIBLING}`)));
    await assertFails(updateDoc(doc(dbAs(KID), `${householdPath}/wallets/${KID}`), { balanceCents: 100000 }));
  });

  it('lets a kid delete only their own wallet, for when they leave', async () => {
    await assertSucceeds(deleteDoc(doc(dbAs(KID), `${householdPath}/wallets/${KID}/entries/e1`)));
    await assertSucceeds(deleteDoc(doc(dbAs(KID), `${householdPath}/wallets/${KID}`)));
    await assertFails(deleteDoc(doc(dbAs(KID), `${householdPath}/wallets/${SIBLING}`)));
  });

  it('lets a parent change a wallet', async () => {
    await assertSucceeds(updateDoc(doc(dbAs(SARAH), `${householdPath}/wallets/${KID}`), { balanceCents: 700 }));
  });
});

describe('reminders', () => {
  const KID = 'kid';
  const SIBLING = 'sibling';
  const householdPath = `households/${HOUSEHOLD_ID}`;
  const remindersPath = `${householdPath}/reminders`;

  function reminder(forUid, extra = {}) {
    return {
      forUid, minuteOfDay: 420, daysOfWeek: [1, 2, 3, 4, 5], people: [forUid], includesAnyone: false, enabled: true,
      updatedAt: Timestamp.now(), ...extra,
    };
  }

  beforeEach(async () => {
    await seed({
      [householdPath]: householdData({ [SARAH]: 'Sarah', [MIKE]: 'Mike', [KID]: 'Kid', [SIBLING]: 'Sibling' }, { kids: [KID, SIBLING] }),
      [`${remindersPath}/sarahs`]: reminder(SARAH, { people: [SARAH, MIKE], includesAnyone: true }),
      [`${remindersPath}/kids`]: reminder(KID),
      [`${remindersPath}/siblings`]: reminder(SIBLING),
    });
  });

  it("lets a parent add, change, and remove their own reminders and a kid's", async () => {
    await assertSucceeds(setDoc(doc(dbAs(MIKE), `${remindersPath}/mikes`), reminder(MIKE, { people: [MIKE, KID] })));
    await assertSucceeds(setDoc(doc(dbAs(SARAH), `${remindersPath}/forKid`), reminder(KID)));
    await assertSucceeds(updateDoc(doc(dbAs(SARAH), `${remindersPath}/kids`), { minuteOfDay: 450 }));
    await assertSucceeds(deleteDoc(doc(dbAs(SARAH), `${remindersPath}/siblings`)));
    await assertSucceeds(getDocs(collection(dbAs(SARAH), remindersPath)));
  });

  it('lets a kid add, read, change, and remove their own reminders about their own chores', async () => {
    await assertSucceeds(setDoc(doc(dbAs(KID), `${remindersPath}/mine`), reminder(KID)));
    await assertSucceeds(getDoc(doc(dbAs(KID), `${remindersPath}/kids`)));
    await assertSucceeds(getDocs(query(collection(dbAs(KID), remindersPath), where('forUid', '==', KID))));
    await assertSucceeds(updateDoc(doc(dbAs(KID), `${remindersPath}/kids`), { enabled: false }));
    await assertSucceeds(deleteDoc(doc(dbAs(KID), `${remindersPath}/kids`)));
  });

  it("denies a kid reminders for someone else, or covering anyone else's chores", async () => {
    await assertFails(setDoc(doc(dbAs(KID), `${remindersPath}/a`), reminder(SARAH)));
    await assertFails(setDoc(doc(dbAs(KID), `${remindersPath}/b`), reminder(KID, { people: [KID, SIBLING] })));
    await assertFails(setDoc(doc(dbAs(KID), `${remindersPath}/c`), reminder(KID, { includesAnyone: true })));
    await assertFails(updateDoc(doc(dbAs(KID), `${remindersPath}/kids`), { people: [KID, SARAH] }));
  });

  it("denies a kid reading or changing anyone else's reminders", async () => {
    await assertFails(getDoc(doc(dbAs(KID), `${remindersPath}/sarahs`)));
    await assertFails(getDoc(doc(dbAs(KID), `${remindersPath}/siblings`)));
    await assertFails(getDocs(collection(dbAs(KID), remindersPath)));
    await assertFails(updateDoc(doc(dbAs(KID), `${remindersPath}/siblings`), { enabled: false }));
    await assertFails(deleteDoc(doc(dbAs(KID), `${remindersPath}/sarahs`)));
    // Taking over someone else's reminder by rewriting it as their own is refused too.
    await assertFails(setDoc(doc(dbAs(KID), `${remindersPath}/siblings`), reminder(KID)));
  });

  it('denies anyone outside the household', async () => {
    await assertFails(getDoc(doc(dbAs(STRANGER), `${remindersPath}/sarahs`)));
    await assertFails(setDoc(doc(dbAs(STRANGER), `${remindersPath}/x`), reminder(STRANGER)));
  });
});
