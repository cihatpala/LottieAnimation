import { readFileSync } from 'node:fs';
import { after, before, beforeEach, test } from 'node:test';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import {
  collection, collectionGroup, deleteDoc, doc, getDoc, getDocs, increment, query, serverTimestamp, setDoc,
  updateDoc, where, writeBatch
} from 'firebase/firestore';

let env;
const db = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).firestore();

const profile = (name) => ({
  name, photoUrl: null, bio: '', followerCount: 0, followingCount: 0, postCount: 0, createdAt: serverTimestamp()
});
const post = (uid, extra = {}) => ({
  type: 'QUIZ', title: 'İngilizce kelimeler', description: '', authorId: uid, authorName: uid, authorPhotoUrl: null,
  originalAuthorName: null, quizCount: 1, questionCount: 2, keywords: ['in'], likeCount: 0, commentCount: 0,
  importCount: 0, createdAt: serverTimestamp(), ...extra
});
const mark = (uid) => ({ uid, createdAt: serverTimestamp() });

const publish = async (uid, id = 'p1') => {
  const d = db(uid);
  await setDoc(doc(d, `posts/${id}/content/tree`), { authorId: uid, categories: [] });
  const batch = writeBatch(d);
  batch.set(doc(d, `posts/${id}`), post(uid));
  batch.update(doc(d, `profiles/${uid}`), { postCount: increment(1) });
  await batch.commit();
};
const like = (uid, by = 1) => {
  const d = db(uid);
  const batch = writeBatch(d);
  if (by === 1) batch.set(doc(d, `posts/p1/likes/${uid}`), mark(uid));
  else batch.delete(doc(d, `posts/p1/likes/${uid}`));
  batch.update(doc(d, 'posts/p1'), { likeCount: increment(by) });
  return batch.commit();
};
const comment = (uid, id = 'c1') => {
  const d = db(uid);
  const batch = writeBatch(d);
  batch.set(doc(d, `posts/p1/comments/${id}`), {
    authorId: uid, authorName: uid, authorPhotoUrl: null, text: 'Teşekkürler', createdAt: serverTimestamp()
  });
  batch.update(doc(d, 'posts/p1'), { commentCount: increment(1), lastCommentId: id });
  return batch.commit();
};
const removeComment = (uid, id = 'c1') => {
  const d = db(uid);
  const batch = writeBatch(d);
  batch.delete(doc(d, `posts/p1/comments/${id}`));
  batch.update(doc(d, 'posts/p1'), { commentCount: increment(-1), lastCommentId: id });
  return batch.commit();
};
const follow = (uid, target, by = 1) => {
  const d = db(uid);
  const batch = writeBatch(d);
  const follower = doc(d, `profiles/${target}/followers/${uid}`);
  const following = doc(d, `profiles/${uid}/following/${target}`);
  if (by === 1) { batch.set(follower, mark(uid)); batch.set(following, mark(target)); }
  else { batch.delete(follower); batch.delete(following); }
  batch.update(doc(d, `profiles/${target}`), { followerCount: increment(by) });
  batch.update(doc(d, `profiles/${uid}`), { followingCount: increment(by) });
  return batch.commit();
};

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-rules', firestore: { rules: readFileSync('../firestore.rules', 'utf8') }
  });
});
after(() => env.cleanup());
beforeEach(async () => {
  await env.clearFirestore();
  for (const uid of ['ali', 'veli', 'can']) await setDoc(doc(db(uid), `profiles/${uid}`), profile(uid));
});

test('a library is private to its owner', async () => {
  await assertSucceeds(setDoc(doc(db('ali'), 'users/ali/quizzes/q'), { name: 'x' }));
  await assertSucceeds(getDoc(doc(db('ali'), 'users/ali/quizzes/q')));
  await assertFails(getDoc(doc(db('veli'), 'users/ali/quizzes/q')));
  await assertFails(setDoc(doc(db('veli'), 'users/ali/quizzes/q'), { name: 'y' }));
  await assertFails(getDoc(doc(db(), 'users/ali/quizzes/q')));
});

test('publishing works and can only be done in your own name', async () => {
  await assertSucceeds(publish('ali'));
  await assertSucceeds(getDoc(doc(db(), 'posts/p1')));
  await assertSucceeds(getDocs(collection(db(), 'posts/p1/content')));
  await assertFails(setDoc(doc(db('veli'), 'posts/p2'), post('ali')));
  await assertFails(setDoc(doc(db('veli'), 'posts/p2'), post('veli', { likeCount: 99 })));
  await assertFails(setDoc(doc(db('veli'), 'posts/p2'), post('veli', { title: 'x'.repeat(81) })));
  await assertFails(setDoc(doc(db(), 'posts/p2'), post('veli')));
});

test('only the author changes a post and its content', async () => {
  await publish('ali');
  await assertSucceeds(updateDoc(doc(db('ali'), 'posts/p1'), { authorName: 'Ali' }));
  await assertFails(updateDoc(doc(db('veli'), 'posts/p1'), { title: 'x' }));
  await assertFails(updateDoc(doc(db('ali'), 'posts/p1'), { likeCount: 50 }));
  await assertFails(setDoc(doc(db('veli'), 'posts/p1/content/extra'), { authorId: 'veli' }));
  await assertFails(setDoc(doc(db('veli'), 'posts/p1/content/tree'), { authorId: 'veli' }));
  await assertFails(deleteDoc(doc(db('veli'), 'posts/p1')));
});

test('a like counts once and only together with its counter', async () => {
  await publish('ali');
  await assertSucceeds(like('veli'));
  await assertFails(like('veli'));
  await assertFails(updateDoc(doc(db('can'), 'posts/p1'), { likeCount: increment(1) }));
  await assertFails(setDoc(doc(db('can'), 'posts/p1/likes/can'), mark('can')));
  await assertFails(like('can', -1));
  await assertSucceeds(like('veli', -1));
  const saved = await getDoc(doc(db(), 'posts/p1'));
  if (saved.data().likeCount !== 0) throw new Error('likeCount should be back to 0');
});

test('an import counts once per person', async () => {
  await publish('ali');
  const take = () => {
    const d = db('veli');
    const batch = writeBatch(d);
    batch.set(doc(d, 'posts/p1/imports/veli'), mark('veli'));
    batch.update(doc(d, 'posts/p1'), { importCount: increment(1) });
    return batch.commit();
  };
  await assertSucceeds(take());
  await assertFails(take());
});

test('comments are deleted by their writer or by the author of the post', async () => {
  await publish('ali');
  await assertSucceeds(comment('veli', 'c1'));
  await assertSucceeds(comment('can', 'c2'));
  await assertFails(removeComment('can', 'c1'));
  await assertSucceeds(removeComment('veli', 'c1'));
  await assertSucceeds(removeComment('ali', 'c2'));
  await assertFails(updateDoc(doc(db('can'), 'posts/p1'), { commentCount: increment(1), lastCommentId: 'fake' }));
});

test('following changes both counters and cannot be faked', async () => {
  await assertSucceeds(follow('veli', 'ali'));
  await assertFails(follow('veli', 'ali'));
  await assertFails(follow('ali', 'ali'));
  await assertFails(updateDoc(doc(db('can'), 'profiles/ali'), { followerCount: increment(1) }));
  await assertFails(updateDoc(doc(db('ali'), 'profiles/ali'), { followerCount: 1000 }));
  await assertSucceeds(follow('veli', 'ali', -1));
});

test('a blocked person cannot comment or follow', async () => {
  await publish('ali');
  await setDoc(doc(db('ali'), 'users/ali/blocks/veli'), mark('veli'));
  await assertFails(comment('veli'));
  await assertFails(follow('veli', 'ali'));
  await assertSucceeds(comment('can'));
});

test('a post can be deleted with everything under it', async () => {
  await publish('ali');
  await like('veli');
  await comment('veli');
  const d = db('ali');
  const batch = writeBatch(d);
  batch.delete(doc(d, 'posts/p1'));
  batch.update(doc(d, 'profiles/ali'), { postCount: increment(-1) });
  await assertSucceeds(batch.commit());
  await assertSucceeds(getDocs(collection(d, 'posts/p1/likes')));
  await assertSucceeds(deleteDoc(doc(d, 'posts/p1/content/tree')));
  await assertSucceeds(deleteDoc(doc(d, 'posts/p1/likes/veli')));
  await assertSucceeds(deleteDoc(doc(d, 'posts/p1/comments/c1')));
});

test('people find only their own traces when deleting an account', async () => {
  await publish('ali');
  await like('veli');
  await comment('veli');
  const mine = (uid, name, field) => getDocs(query(collectionGroup(db('veli'), name), where(field, '==', uid)));
  await assertSucceeds(mine('veli', 'likes', 'uid'));
  await assertSucceeds(mine('veli', 'comments', 'authorId'));
  await assertFails(mine('can', 'likes', 'uid'));
});

test('reports can be sent but not read', async () => {
  const report = { target: 'POST', targetId: 'p1', reason: 'spam', reporterId: 'veli', createdAt: serverTimestamp() };
  await assertSucceeds(setDoc(doc(db('veli'), 'reports/r1'), report));
  await assertFails(getDoc(doc(db('veli'), 'reports/r1')));
  await assertFails(setDoc(doc(db('can'), 'reports/r2'), report));
});
