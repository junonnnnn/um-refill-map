// Firestore rules tests. Run only against the local emulator (project "demo-um-refill"),
// never the live um-borrow-buddy project. See package.json "test".
import { after, before, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import {
  Bytes,
  Timestamp,
  collection,
  deleteDoc,
  doc,
  getCountFromServer,
  getDoc,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';

const CREATED_AT = Timestamp.fromDate(new Date('2026-12-01T08:00:00Z'));

let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-um-refill',
    firestore: {
      rules: readFileSync(new URL('../../firestore.rules', import.meta.url), 'utf8'),
      host: '127.0.0.1',
      port: 8085,
    },
  });
});

after(async () => {
  await env?.cleanup();
});

beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    for (const [uid, role] of [['reporter', 'REPORTER'], ['staff', 'MAINTENANCE_STAFF'], ['admin', 'ADMIN']]) {
      await setDoc(doc(db, 'users', uid), {
        uid, email: `${uid}@siswa.um.edu.my`, role,
        displayName: uid, faculty: 'FSKTM', residentialCollege: 'KK12',
        createdAt: CREATED_AT, updatedAt: CREATED_AT,
      });
    }
    await setDoc(doc(db, 'refill_stations', 'fsktm-001'), { name: 'FSKTM Block A', status: 'AVAILABLE' });
    await setDoc(doc(db, 'maintenance_reports', 'open-1'), storedReport('OPEN'));
  });
});

// ------------------------------------------------------------------ identities

const verified = (uid, email = `${uid}@siswa.um.edu.my`) =>
  env.authenticatedContext(uid, { email, email_verified: true }).firestore();
const reporter = () => verified('reporter');
const staff = () => verified('staff');
const admin = () => verified('admin');
const unverifiedReporter = () =>
  env.authenticatedContext('reporter', { email: 'reporter@siswa.um.edu.my', email_verified: false }).firestore();
const nonUmUser = () => verified('outsider', 'outsider@gmail.com');
const signedOut = () => env.unauthenticatedContext().firestore();

// ------------------------------------------------------------------ payloads

/** What Module 3's IssueReportDraft.toFirestoreMap writes. */
function module3Report(overrides = {}) {
  return {
    stationId: 'fsktm-001',
    stationName: 'FSKTM Block A',
    category: 'Leaking',
    description: 'Water pooling under the tap',
    status: 'OPEN',
    reporterUid: 'reporter',
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

function storedReport(status, timeline) {
  const report = {
    stationId: 'fsktm-001', stationName: 'FSKTM Block A', category: 'Leaking',
    description: 'Water pooling', status, reporterUid: 'reporter',
    createdAt: CREATED_AT, updatedAt: CREATED_AT,
  };
  if (timeline) report.timeline = timeline;
  return report;
}

/** Module 4's synthesized first entry when a report has no timeline (MaintenanceReport.fromMap). */
const placeholderEntry = (status) =>
  ({ status, note: 'Report logged', photoUrl: null, updatedBy: null, timestamp: CREATED_AT });

const staffEntry = (status, note = 'Replaced the valve') =>
  ({ status, note, photoUrl: null, updatedBy: 'Ali (Staff)', timestamp: Timestamp.now() });

const newId = () => `new-${Math.random().toString(36).slice(2)}`;
const newReportRef = (db) => doc(db, 'maintenance_reports', newId());
const openReport = (db) => doc(db, 'maintenance_reports', 'open-1');

/** Matches ReportPhoto.MAX_BYTES (700 KiB). */
const MAX_PHOTO_BYTES = 700 * 1024;
const jpegBytes = (size = 2048) => Bytes.fromUint8Array(new Uint8Array(size).fill(0xff));

/** What Module 3's ReportPhoto.toFirestoreMap writes. */
function module3Photo(overrides = {}) {
  return {
    image: jpegBytes(),
    contentType: 'image/jpeg',
    reporterUid: 'reporter',
    createdAt: serverTimestamp(),
    ...overrides,
  };
}

/** IssueReportRepository.submit with a photo: report and photo in one batch, same ID. */
function fileWithPhoto(db, { report = {}, photo = {}, id = newId() } = {}) {
  const batch = writeBatch(db);
  batch.set(doc(db, 'maintenance_reports', id), module3Report({ hasPhoto: true, ...report }));
  batch.set(doc(db, 'maintenance_report_photos', id), module3Photo(photo));
  return batch.commit();
}

// ------------------------------------------------------------------ tests

describe('reads', () => {
  test('verified UM users read stations and reports', async () => {
    await assertSucceeds(getDoc(doc(reporter(), 'refill_stations', 'fsktm-001')));
    await assertSucceeds(getDoc(openReport(reporter())));
  });

  test('unverified, non-UM and signed-out users cannot read stations', async () => {
    for (const db of [unverifiedReporter(), nonUmUser(), signedOut()]) {
      await assertFails(getDoc(doc(db, 'refill_stations', 'fsktm-001')));
    }
  });
});

describe('Module 3 creates reports', () => {
  test('a verified reporter files the exact Module 3 payload', async () => {
    await assertSucceeds(setDoc(newReportRef(reporter()), module3Report()));
  });

  test('staff may also file a report as themselves', async () => {
    await assertSucceeds(setDoc(newReportRef(staff()), module3Report({ reporterUid: 'staff' })));
  });

  test('cannot file as someone else', async () => {
    await assertFails(setDoc(newReportRef(reporter()), module3Report({ reporterUid: 'staff' })));
  });

  test('needs a verified UM account with a profile', async () => {
    await assertFails(setDoc(newReportRef(unverifiedReporter()), module3Report()));
    await assertFails(setDoc(newReportRef(signedOut()), module3Report()));
    await assertFails(setDoc(newReportRef(verified('noprofile')), module3Report({ reporterUid: 'noprofile' })));
  });

  test('must start OPEN with no extra or missing fields', async () => {
    const db = reporter();
    await assertFails(setDoc(newReportRef(db), module3Report({ status: 'IN_PROGRESS' })));
    await assertFails(setDoc(newReportRef(db), module3Report({ priority: 'URGENT' })));
    await assertFails(setDoc(newReportRef(db), module3Report({ userEmail: 'reporter@siswa.um.edu.my' })));
    await assertFails(setDoc(newReportRef(db), module3Report({ timeline: [] })));
    const { category, ...missingCategory } = module3Report();
    await assertFails(setDoc(newReportRef(db), missingCategory));
  });

  test('station must exist and use a canonical ID', async () => {
    const db = reporter();
    await assertFails(setDoc(newReportRef(db), module3Report({ stationId: 'no-such-station' })));
    await assertFails(setDoc(newReportRef(db), module3Report({ stationId: '../users/reporter' })));
  });

  test('description must be 1-1000 non-blank characters', async () => {
    const db = reporter();
    await assertFails(setDoc(newReportRef(db), module3Report({ description: '   ' })));
    await assertFails(setDoc(newReportRef(db), module3Report({ description: 'x'.repeat(1001) })));
    await assertSucceeds(setDoc(newReportRef(db), module3Report({ description: 'x'.repeat(1000) })));
  });

  test('timestamps must be server time', async () => {
    await assertFails(setDoc(newReportRef(reporter()), module3Report({ createdAt: CREATED_AT })));
  });
});

describe('Module 3 report photos', () => {
  test('a report and its photo are filed together and readable by verified UM users', async () => {
    const id = newId();
    await assertSucceeds(fileWithPhoto(reporter(), { id }));
    await assertSucceeds(getDoc(doc(staff(), 'maintenance_report_photos', id)));
    await assertFails(getDoc(doc(unverifiedReporter(), 'maintenance_report_photos', id)));
    await assertFails(getDoc(doc(signedOut(), 'maintenance_report_photos', id)));
  });

  test('photo up to 700 KiB is accepted, larger is rejected', async () => {
    await assertSucceeds(fileWithPhoto(reporter(), { photo: { image: jpegBytes(MAX_PHOTO_BYTES) } }));
    await assertFails(fileWithPhoto(reporter(), { photo: { image: jpegBytes(MAX_PHOTO_BYTES + 1) } }));
    await assertFails(fileWithPhoto(reporter(), { photo: { image: jpegBytes(0) } }));
  });

  test('hasPhoto and the photo document must come together', async () => {
    const db = reporter();
    await assertFails(setDoc(newReportRef(db), module3Report({ hasPhoto: true })));
    await assertFails(setDoc(doc(db, 'maintenance_report_photos', newId()), module3Photo()));
    await assertFails(fileWithPhoto(db, { report: { hasPhoto: false } }));
  });

  test('cannot add a photo to an existing report', async () => {
    await assertFails(setDoc(doc(reporter(), 'maintenance_report_photos', 'open-1'), module3Photo()));
  });

  test('photo must belong to the filer and be a plain JPEG record', async () => {
    const db = reporter();
    await assertFails(fileWithPhoto(db, { photo: { reporterUid: 'staff' } }));
    await assertFails(fileWithPhoto(db, { photo: { contentType: 'image/png' } }));
    await assertFails(fileWithPhoto(db, { photo: { image: 'not-bytes' } }));
    await assertFails(fileWithPhoto(db, { photo: { caption: 'extra field' } }));
    await assertFails(fileWithPhoto(db, { photo: { createdAt: CREATED_AT } }));
  });

  test('nobody edits or deletes a photo', async () => {
    const id = newId();
    await assertSucceeds(fileWithPhoto(reporter(), { id }));
    for (const db of [reporter(), staff(), admin()]) {
      await assertFails(updateDoc(doc(db, 'maintenance_report_photos', id), { image: jpegBytes(16) }));
      await assertFails(deleteDoc(doc(db, 'maintenance_report_photos', id)));
    }
  });

  test('staff cannot flip hasPhoto when updating status', async () => {
    await assertFails(updateDoc(openReport(staff()), {
      status: 'IN_PROGRESS', hasPhoto: true,
      timeline: [placeholderEntry('OPEN'), staffEntry('IN_PROGRESS')],
    }));
  });
});

describe('Module 4 updates status', () => {
  test('staff moves a report without a timeline to IN_PROGRESS (placeholder + new entry)', async () => {
    await assertSucceeds(updateDoc(openReport(staff()), {
      status: 'IN_PROGRESS',
      timeline: [placeholderEntry('OPEN'), staffEntry('IN_PROGRESS')],
    }));
  });

  test('staff adds more progress, then resolves; admin is allowed too', async () => {
    const first = [placeholderEntry('OPEN'), staffEntry('IN_PROGRESS')];
    await assertSucceeds(updateDoc(openReport(staff()), { status: 'IN_PROGRESS', timeline: first }));
    const second = [...first, staffEntry('IN_PROGRESS', 'Waiting for parts')];
    await assertSucceeds(updateDoc(openReport(staff()), { status: 'IN_PROGRESS', timeline: second }));
    await assertSucceeds(updateDoc(openReport(admin()), {
      status: 'RESOLVED', timeline: [...second, staffEntry('RESOLVED', 'Fixed')],
    }));
  });

  test('reporters and non-UM users cannot update', async () => {
    const update = { status: 'IN_PROGRESS', timeline: [placeholderEntry('OPEN'), staffEntry('IN_PROGRESS')] };
    await assertFails(updateDoc(openReport(reporter()), update));
    await assertFails(updateDoc(openReport(nonUmUser()), update));
  });

  test('staff cannot change report content', async () => {
    await assertFails(updateDoc(openReport(staff()), {
      status: 'IN_PROGRESS', description: 'Edited',
      timeline: [placeholderEntry('OPEN'), staffEntry('IN_PROGRESS')],
    }));
  });

  test('staff cannot rewrite or skip timeline history', async () => {
    const history = [placeholderEntry('OPEN'), staffEntry('IN_PROGRESS')];
    await env.withSecurityRulesDisabled((c) =>
      setDoc(doc(c.firestore(), 'maintenance_reports', 'open-1'), storedReport('IN_PROGRESS', history)));
    const db = staff();
    await assertFails(updateDoc(openReport(db), {
      status: 'RESOLVED',
      timeline: [{ ...history[0], note: 'Rewritten' }, history[1], staffEntry('RESOLVED')],
    }));
    await assertFails(updateDoc(openReport(db), {
      status: 'RESOLVED', timeline: [...history, staffEntry('IN_PROGRESS'), staffEntry('RESOLVED')],
    }));
    await assertFails(updateDoc(openReport(db), { status: 'RESOLVED', timeline: history }));
  });

  test('only OPEN/IN_PROGRESS -> IN_PROGRESS/RESOLVED, with a matching entry', async () => {
    const db = staff();
    await assertFails(updateDoc(openReport(db), {
      status: 'CLOSED', timeline: [placeholderEntry('OPEN'), staffEntry('CLOSED')],
    }));
    await assertFails(updateDoc(openReport(db), {
      status: 'RESOLVED', timeline: [placeholderEntry('OPEN'), staffEntry('IN_PROGRESS')],
    }));
    await env.withSecurityRulesDisabled((c) =>
      setDoc(doc(c.firestore(), 'maintenance_reports', 'open-1'), storedReport('RESOLVED', [staffEntry('RESOLVED')])));
    await assertFails(updateDoc(openReport(db), {
      status: 'IN_PROGRESS', timeline: [staffEntry('RESOLVED'), staffEntry('IN_PROGRESS')],
    }));
  });
});

/** What Module 4's UpdatePhoto.toFirestoreMap writes. */
function module4Photo(overrides = {}) {
  return {
    image: jpegBytes(),
    contentType: 'image/jpeg',
    reportId: 'open-1',
    uploaderUid: 'staff',
    createdAt: serverTimestamp(),
    ...overrides,
  };
}

const newPhotoId = () => `p${Math.random().toString(36).slice(2)}`;

/**
 * MaintenanceRepository.persistStatusUpdate with a photo: the report update and the photo
 * document in one batch, the new timeline entry naming the photo.
 */
function updateWithPhoto(db, { status = 'IN_PROGRESS', photoId = newPhotoId(), entry = {}, photo = {},
                               reportId = 'open-1', history = [placeholderEntry('OPEN')] } = {}) {
  const batch = writeBatch(db);
  batch.update(doc(db, 'maintenance_reports', reportId), {
    status, timeline: [...history, { ...staffEntry(status), photoId, ...entry }],
  });
  batch.set(doc(db, 'maintenance_update_photos', photoId), module4Photo({ reportId, ...photo }));
  return batch.commit();
}

describe('Module 4 staff update photos', () => {
  test('staff save an update with a photo, readable by verified UM users', async () => {
    const photoId = newPhotoId();
    await assertSucceeds(updateWithPhoto(staff(), { photoId }));
    await assertSucceeds(getDoc(doc(reporter(), 'maintenance_update_photos', photoId)));
    await assertFails(getDoc(doc(unverifiedReporter(), 'maintenance_update_photos', photoId)));
    await assertFails(getDoc(doc(signedOut(), 'maintenance_update_photos', photoId)));
  });

  test('admin may resolve with an after-repair photo', async () => {
    await assertSucceeds(updateWithPhoto(admin(), { status: 'RESOLVED', photo: { uploaderUid: 'admin' } }));
  });

  test('later updates keep the earlier photo entry unchanged', async () => {
    const photoId = newPhotoId();
    await assertSucceeds(updateWithPhoto(staff(), { photoId }));
    let history;
    await env.withSecurityRulesDisabled(async (c) => {
      history = (await getDoc(doc(c.firestore(), 'maintenance_reports', 'open-1'))).data().timeline;
    });
    assert.equal(history[1].photoId, photoId);
    await assertSucceeds(updateDoc(openReport(staff()), {
      status: 'RESOLVED', timeline: [...history, staffEntry('RESOLVED', 'Fixed')],
    }));
  });

  test('photo up to 700 KiB is accepted, larger or empty is rejected', async () => {
    await assertSucceeds(updateWithPhoto(staff(), { photo: { image: jpegBytes(MAX_PHOTO_BYTES) } }));
    await assertFails(updateWithPhoto(staff(), { photo: { image: jpegBytes(MAX_PHOTO_BYTES + 1) } }));
    await assertFails(updateWithPhoto(staff(), { photo: { image: jpegBytes(0) } }));
  });

  test('reporters cannot attach staff photos', async () => {
    await assertFails(updateWithPhoto(reporter(), { photo: { uploaderUid: 'reporter' } }));
    await assertFails(setDoc(doc(reporter(), 'maintenance_update_photos', newPhotoId()),
      module4Photo({ uploaderUid: 'reporter' })));
  });

  test('timeline entry and photo document must come together', async () => {
    // Entry names a photo that is never written.
    await assertFails(updateDoc(openReport(staff()), {
      status: 'IN_PROGRESS',
      timeline: [placeholderEntry('OPEN'), { ...staffEntry('IN_PROGRESS'), photoId: newPhotoId() }],
    }));
    // Photo written on its own, not named by a new entry.
    await assertFails(setDoc(doc(staff(), 'maintenance_update_photos', newPhotoId()), module4Photo()));
  });

  test('photo must belong to the uploader and the updated report', async () => {
    await env.withSecurityRulesDisabled((c) =>
      setDoc(doc(c.firestore(), 'maintenance_reports', 'open-2'), storedReport('OPEN')));
    const db = staff();
    await assertFails(updateWithPhoto(db, { photo: { uploaderUid: 'admin' } }));
    await assertFails(updateWithPhoto(db, { photo: { reportId: 'open-2' } }));
    await assertFails(updateWithPhoto(db, { photo: { contentType: 'image/png' } }));
    await assertFails(updateWithPhoto(db, { photo: { image: 'not-bytes' } }));
    await assertFails(updateWithPhoto(db, { photo: { caption: 'extra field' } }));
    await assertFails(updateWithPhoto(db, { photo: { createdAt: CREATED_AT } }));
    await assertFails(updateWithPhoto(db, { photoId: 'bad_id' }));
  });

  test('nobody edits or deletes a staff photo', async () => {
    const photoId = newPhotoId();
    await assertSucceeds(updateWithPhoto(staff(), { photoId }));
    for (const db of [reporter(), staff(), admin()]) {
      await assertFails(updateDoc(doc(db, 'maintenance_update_photos', photoId), { image: jpegBytes(16) }));
      await assertFails(deleteDoc(doc(db, 'maintenance_update_photos', photoId)));
    }
  });
});

// ------------------------------------------------------------------ Module 6

const neighbour = () => verified('neighbour');
/** Verified UM account without a users/{uid} profile. */
const noProfile = () => verified('ghost');

async function seedModule6() {
  await env.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(doc(db, 'users', 'neighbour'), {
      uid: 'neighbour', email: 'neighbour@siswa.um.edu.my', role: 'REPORTER',
      displayName: 'neighbour', faculty: 'FSKTM', residentialCollege: 'KK12',
      createdAt: CREATED_AT, updatedAt: CREATED_AT,
    });
    await setDoc(doc(db, 'maintenance_reports', 'progress-1'), storedReport('IN_PROGRESS'));
    await setDoc(doc(db, 'maintenance_reports', 'resolved-1'), storedReport('RESOLVED'));
  });
}

/** What Module 6's ReportConfirmation.toFirestoreMap writes. */
function confirmation(uid, overrides = {}) {
  return { reportId: 'open-1', stationId: 'fsktm-001', uid, createdAt: serverTimestamp(), ...overrides };
}

const confirmationRef = (db, reportId, uid) => doc(db, 'report_confirmations', `${reportId}_${uid}`);

/** What Module 6's StationCheckIn.toFirestoreMap writes. */
function checkIn(uid, overrides = {}) {
  return { stationId: 'fsktm-001', uid, status: 'WORKING', updatedAt: serverTimestamp(), ...overrides };
}

const checkInRef = (db, uid, stationId = 'fsktm-001') => doc(db, 'station_checkins', `${stationId}_${uid}`);

const countWhere = async (db, path, field, value) =>
  (await getCountFromServer(query(collection(db, path), where(field, '==', value)))).data().count;

describe('Module 6 report confirmations', () => {
  beforeEach(seedModule6);

  test('a reporter confirms someone else\'s open report; verified users and staff count it', async () => {
    await assertSucceeds(setDoc(confirmationRef(neighbour(), 'open-1', 'neighbour'), confirmation('neighbour')));
    assert.equal(await countWhere(staff(), 'report_confirmations', 'reportId', 'open-1'), 1);
    assert.equal(await countWhere(reporter(), 'report_confirmations', 'reportId', 'open-1'), 1);
    assert.equal(await countWhere(neighbour(), 'report_confirmations', 'uid', 'neighbour'), 1);
    await assertFails(getDoc(confirmationRef(nonUmUser(), 'open-1', 'neighbour')));
  });

  test('in-progress reports take confirmations; resolved ones do not', async () => {
    await assertSucceeds(setDoc(confirmationRef(neighbour(), 'progress-1', 'neighbour'),
      confirmation('neighbour', { reportId: 'progress-1' })));
    await assertFails(setDoc(confirmationRef(neighbour(), 'resolved-1', 'neighbour'),
      confirmation('neighbour', { reportId: 'resolved-1' })));
  });

  test('one per reporter per report', async () => {
    const db = neighbour();
    await assertSucceeds(setDoc(confirmationRef(db, 'open-1', 'neighbour'), confirmation('neighbour')));
    await assertFails(setDoc(confirmationRef(db, 'open-1', 'neighbour'), confirmation('neighbour')));
    await assertFails(setDoc(doc(db, 'report_confirmations', 'open-1_neighbour-again'), confirmation('neighbour')));
    await assertFails(setDoc(doc(db, 'report_confirmations', 'anything'), confirmation('neighbour')));
  });

  test('no confirming your own report, and staff/admin only read the count', async () => {
    await assertFails(setDoc(confirmationRef(reporter(), 'open-1', 'reporter'), confirmation('reporter')));
    await assertFails(setDoc(confirmationRef(staff(), 'open-1', 'staff'), confirmation('staff')));
    await assertFails(setDoc(confirmationRef(admin(), 'open-1', 'admin'), confirmation('admin')));
  });

  test('must be the exact payload for an existing report, as yourself, with a profile', async () => {
    const db = neighbour();
    await assertFails(setDoc(confirmationRef(db, 'open-1', 'neighbour'), confirmation('reporter')));
    await assertFails(setDoc(confirmationRef(db, 'open-1', 'neighbour'), confirmation('neighbour', { stationId: 'fsktm-002' })));
    await assertFails(setDoc(confirmationRef(db, 'open-1', 'neighbour'), confirmation('neighbour', { createdAt: CREATED_AT })));
    await assertFails(setDoc(confirmationRef(db, 'open-1', 'neighbour'), confirmation('neighbour', { note: 'extra' })));
    await assertFails(setDoc(confirmationRef(db, 'missing-1', 'neighbour'), confirmation('neighbour', { reportId: 'missing-1' })));
    await assertFails(setDoc(confirmationRef(noProfile(), 'open-1', 'ghost'), confirmation('ghost')));
    const unverified = env.authenticatedContext('neighbour',
      { email: 'neighbour@siswa.um.edu.my', email_verified: false }).firestore();
    await assertFails(setDoc(confirmationRef(unverified, 'open-1', 'neighbour'), confirmation('neighbour')));
  });

  test('people take back only their own confirmation, and it never changes the report', async () => {
    await assertSucceeds(setDoc(confirmationRef(neighbour(), 'open-1', 'neighbour'), confirmation('neighbour')));
    await assertFails(deleteDoc(confirmationRef(reporter(), 'open-1', 'neighbour')));
    await assertFails(deleteDoc(confirmationRef(staff(), 'open-1', 'neighbour')));
    await assertSucceeds(deleteDoc(confirmationRef(neighbour(), 'open-1', 'neighbour')));
    await assertFails(updateDoc(openReport(neighbour()), { status: 'RESOLVED' }));
  });
});

describe('Module 6 station check-ins', () => {
  beforeEach(seedModule6);

  test('any verified UM user with a profile checks in, then replaces it; everyone counts', async () => {
    await assertSucceeds(setDoc(checkInRef(reporter(), 'reporter'), checkIn('reporter')));
    await assertSucceeds(setDoc(checkInRef(staff(), 'staff'), checkIn('staff', { status: 'SLOW' })));
    await assertSucceeds(setDoc(checkInRef(reporter(), 'reporter'), checkIn('reporter', { status: 'NOT_WORKING' })));
    assert.equal(await countWhere(neighbour(), 'station_checkins', 'stationId', 'fsktm-001'), 2);
    assert.equal(await countWhere(reporter(), 'station_checkins', 'uid', 'reporter'), 1);
    await assertFails(getDoc(checkInRef(signedOut(), 'reporter')));
  });

  test('one per user per station, as yourself, with an allowed status', async () => {
    const db = reporter();
    await assertFails(setDoc(doc(db, 'station_checkins', 'fsktm-001_reporter-2'), checkIn('reporter')));
    await assertFails(setDoc(checkInRef(db, 'neighbour'), checkIn('neighbour')));
    await assertFails(setDoc(checkInRef(db, 'reporter'), checkIn('neighbour')));
    await assertFails(setDoc(checkInRef(db, 'reporter'), checkIn('reporter', { status: 'BROKEN' })));
    await assertFails(setDoc(checkInRef(db, 'reporter'), checkIn('reporter', { updatedAt: CREATED_AT })));
    await assertFails(setDoc(checkInRef(db, 'reporter'), checkIn('reporter', { comment: 'free text' })));
  });

  test('the station must exist, and the user needs a verified UM account and a profile', async () => {
    await assertFails(setDoc(checkInRef(reporter(), 'reporter', 'nowhere-9'), checkIn('reporter', { stationId: 'nowhere-9' })));
    await assertFails(setDoc(checkInRef(noProfile(), 'ghost'), checkIn('ghost')));
    await assertFails(setDoc(checkInRef(nonUmUser(), 'outsider'), checkIn('outsider')));
    await assertFails(setDoc(checkInRef(unverifiedReporter(), 'reporter'), checkIn('reporter')));
  });

  test('people remove only their own check-in, and it never changes the station', async () => {
    await assertSucceeds(setDoc(checkInRef(reporter(), 'reporter'), checkIn('reporter')));
    await assertFails(deleteDoc(checkInRef(neighbour(), 'reporter')));
    await assertFails(deleteDoc(checkInRef(staff(), 'reporter')));
    await assertSucceeds(deleteDoc(checkInRef(reporter(), 'reporter')));
    await assertFails(updateDoc(doc(reporter(), 'refill_stations', 'fsktm-001'), { status: 'OUT_OF_SERVICE' }));
  });
});

describe('deletes and existing Module 1 rules', () => {
  test('nobody deletes reports', async () => {
    for (const db of [reporter(), staff(), admin()]) {
      await assertFails(deleteDoc(openReport(db)));
    }
  });

  test('users still cannot promote themselves', async () => {
    await assertFails(updateDoc(doc(reporter(), 'users', 'reporter'), { role: 'ADMIN' }));
    await assertSucceeds(updateDoc(doc(reporter(), 'users', 'reporter'), { displayName: 'New name' }));
  });
});
