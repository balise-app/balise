// Firestore rules tests. Run offline against the emulator: `npm install && npm test` in this folder (demo- project, no login).
// The emulator needs JDK 21+, e.g. JAVA_HOME=/opt/android-studio/jbr. It writes firestore-debug.log at the repo root.
import { readFileSync } from 'node:fs';
import { after, before, beforeEach, test } from 'node:test';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import {
  Timestamp, collection, deleteDoc, doc, getDoc, getDocs, query, serverTimestamp, setDoc, updateDoc,
  where, writeBatch,
} from 'firebase/firestore';

let env;
const today = Math.floor(Date.now() / 86400000);
const ann = () => env.authenticatedContext('ann', { email: 'Ann@Example.com' }).firestore();
const bob = () => env.authenticatedContext('bob', { email: 'bob@example.com' }).firestore();
const eve = () => env.authenticatedContext('eve', { email: 'eve@example.com' }).firestore();

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-balise',
    firestore: { rules: readFileSync(new URL('../../firestore.rules', import.meta.url), 'utf8') },
  });
});
after(() => env.cleanup());
beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    for (const [uid, name, colour] of [['ann', 'Ann', 1], ['bob', 'Bob', 2], ['eve', 'Eve', 3]]) {
      await setDoc(doc(db, 'users', uid), { displayName: name, nameLower: name.toLowerCase(), emailLower: `${uid}@example.com`, colour, createdAt: Timestamp.now() });
    }
  });
});

const user = (name, email) => ({ displayName: name, nameLower: name.toLowerCase(), emailLower: email, colour: 5, createdAt: serverTimestamp() });
const day = (over = {}) => ({
  uid: 'ann', name: 'Ann', epochDay: today, resortId: 'r1', vertical: 5000, topSpeed: 80.5, bestAir: 1.2,
  flags: [], clean: true, updatedAt: serverTimestamp(), ...over,
});
const live = (over = {}) => ({
  lat: 45.9, lon: 6.8, where: 'Piste 12', allowed: ['bob'], updatedAt: serverTimestamp(),
  expiresAt: Timestamp.fromMillis(Date.now() + 24 * 3600e3), ...over,
});

test('users: owner creates own profile with own email; others cannot read it', async () => {
  await env.clearFirestore();
  await assertSucceeds(setDoc(doc(ann(), 'users/ann'), user('Ann', 'ann@example.com')));
  await assertFails(setDoc(doc(eve(), 'users/ann'), user('Ann', 'ann@example.com')));
  await assertFails(setDoc(doc(eve(), 'users/eve'), user('Eve', 'ann@example.com')));
  await assertFails(setDoc(doc(eve(), 'users/eve'), { ...user('Eve', 'eve@example.com'), admin: true }));
  await assertFails(getDoc(doc(bob(), 'users/ann')));
});

test('emailIndex: claim only own email; get ok, list denied', async () => {
  await assertSucceeds(setDoc(doc(ann(), 'emailIndex/ann@example.com'), { uid: 'ann' }));
  await assertFails(setDoc(doc(eve(), 'emailIndex/bob@example.com'), { uid: 'eve' }));
  await assertFails(setDoc(doc(eve(), 'emailIndex/eve@example.com'), { uid: 'ann' }));
  await assertSucceeds(getDoc(doc(bob(), 'emailIndex/ann@example.com')));
  await assertFails(getDocs(collection(bob(), 'emailIndex')));
  await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'emailIndex/ann@example.com')));
});

test('friend handshake', async () => {
  const req = { from: 'ann', to: 'bob', fromName: 'Ann', fromColour: 1, status: 'pending', createdAt: serverTimestamp() };
  await assertFails(setDoc(doc(ann(), 'friendRequests/ann_bob'), { ...req, fromName: 'Bob' }));
  await assertFails(setDoc(doc(ann(), 'friendRequests/ann_bob'), { ...req, status: 'accepted' }));
  await assertFails(setDoc(doc(eve(), 'friendRequests/ann_bob'), req));
  await assertSucceeds(setDoc(doc(ann(), 'friendRequests/ann_bob'), req));
  // No friend docs before acceptance, on either side.
  await assertFails(setDoc(doc(ann(), 'users/ann/friends/bob'), { name: 'Bob', colour: 2, since: serverTimestamp() }));
  await assertFails(setDoc(doc(bob(), 'users/bob/friends/ann'), { name: 'Ann', colour: 1, since: serverTimestamp() }));
  // Sender cannot accept for the recipient.
  await assertFails(updateDoc(doc(ann(), 'friendRequests/ann_bob'), { status: 'accepted', toName: 'Bob', toColour: 2 }));
  await assertSucceeds(getDocs(query(collection(bob(), 'friendRequests'), where('to', '==', 'bob'), where('status', '==', 'pending'))));
  await assertFails(getDocs(collection(eve(), 'friendRequests')));
  // Recipient accepts in one batch.
  const b = bob();
  await assertSucceeds(writeBatch(b)
    .set(doc(b, 'users/bob/friends/ann'), { name: 'Ann', colour: 1, since: serverTimestamp() })
    .update(doc(b, 'friendRequests/ann_bob'), { status: 'accepted', toName: 'Bob', toColour: 2 })
    .commit());
  // Sender completes; a spoofed name fails.
  await assertFails(setDoc(doc(ann(), 'users/ann/friends/bob'), { name: 'Boss', colour: 2, since: serverTimestamp() }));
  await assertSucceeds(setDoc(doc(ann(), 'users/ann/friends/bob'), { name: 'Bob', colour: 2, since: serverTimestamp() }));
  await assertSucceeds(deleteDoc(doc(ann(), 'friendRequests/ann_bob')));
  // Bob may remove himself from Ann's list; Eve may not.
  await assertFails(deleteDoc(doc(eve(), 'users/ann/friends/bob')));
  await assertSucceeds(deleteDoc(doc(bob(), 'users/ann/friends/bob')));
});

test('days: valid publish, ranges, flags, spoofing', async () => {
  const ref = (db, id = `ann_${today}`) => doc(db, 'days', id);
  await assertSucceeds(setDoc(ref(ann()), day()));
  await assertSucceeds(setDoc(ref(ann()), day({ flags: ['TooFast'], clean: false, resortId: null })));
  await assertFails(setDoc(ref(ann()), day({ topSpeed: 200 })));
  await assertFails(setDoc(ref(ann()), day({ vertical: 30001 })));
  await assertFails(setDoc(ref(ann()), day({ bestAir: 6 })));
  await assertFails(setDoc(ref(ann()), day({ vertical: -1 })));
  await assertFails(setDoc(ref(ann()), day({ flags: ['TooFast'], clean: true })));
  await assertFails(setDoc(ref(ann()), day({ flags: ['whatever'], clean: false })));
  await assertFails(setDoc(ref(ann()), day({ name: 'Bob' })));
  await assertFails(setDoc(ref(ann()), day({ updatedAt: Timestamp.fromMillis(0) })));
  await assertFails(setDoc(ref(ann()), day({ extra: 1 })));
  await assertFails(setDoc(ref(ann(), `ann_${today + 5}`), day({ epochDay: today + 5 })));
  await assertFails(setDoc(ref(eve(), `ann_${today}`), day()));
  await assertFails(setDoc(ref(eve(), `eve_${today}`), day()));
  // Resort and friends board queries.
  await assertSucceeds(getDocs(query(collection(bob(), 'days'), where('resortId', '==', 'r1'), where('epochDay', '==', today), where('clean', '==', true))));
  await assertSucceeds(getDocs(query(collection(bob(), 'days'), where('uid', 'in', ['ann', 'bob']), where('epochDay', '==', today))));
  await assertFails(getDocs(collection(env.unauthenticatedContext().firestore(), 'days')));
  await assertFails(deleteDoc(ref(eve())));
});

test('live: only allowed uids read; owner-only, bounded writes', async () => {
  await assertSucceeds(setDoc(doc(ann(), 'live/ann'), live()));
  await assertSucceeds(getDocs(query(collection(bob(), 'live'), where('allowed', 'array-contains', 'bob'))));
  await assertFails(getDoc(doc(eve(), 'live/ann')));
  await assertFails(getDocs(query(collection(eve(), 'live'), where('allowed', 'array-contains', 'bob'))));
  await assertFails(setDoc(doc(eve(), 'live/ann'), live()));
  await assertFails(setDoc(doc(ann(), 'live/ann'), live({ expiresAt: Timestamp.fromMillis(Date.now() + 72 * 3600e3) })));
  await assertFails(setDoc(doc(ann(), 'live/ann'), live({ lat: 91 })));
  await assertFails(setDoc(doc(ann(), 'live/ann'), live({ allowed: [] })));
  await assertFails(setDoc(doc(ann(), 'live/ann'), live({ where: 'x'.repeat(81) })));
  await assertFails(deleteDoc(doc(bob(), 'live/ann')));
  await assertSucceeds(deleteDoc(doc(ann(), 'live/ann')));
});
