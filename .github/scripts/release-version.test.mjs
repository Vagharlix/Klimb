import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import { appVersionOf, releaseOf } from './release-version.mjs';

const noteFiles = ['1.0.0.md', '1.1.0.md', 'unreleased.md'];

test('publishes the app version once its notes are there', () => {
  assert.deepEqual(releaseOf({ appVersion: '1.1.0', noteFiles, tags: ['v1.0.0'] }), { publish: true, version: '1.1.0', prerelease: false });
});

test('does nothing when the version is already released or has no notes', () => {
  assert.equal(releaseOf({ appVersion: '1.1.0', noteFiles, tags: ['v1.0.0', 'v1.1.0'] }).publish, false);
  assert.equal(releaseOf({ appVersion: '1.0.0', noteFiles: ['unreleased.md'], tags: [] }).publish, false);
});

test('marks a version with a suffix as a pre-release', () => {
  assert.equal(releaseOf({ appVersion: '2.0.0-rc.1', noteFiles: ['2.0.0-rc.1.md'], tags: [] }).prerelease, true);
});

test('fails when the notes and the app version disagree', () => {
  assert.throws(() => releaseOf({ appVersion: '1.0.0', noteFiles, tags: ['v1.0.0'] }), /notes for 1\.1\.0/);
});

test('reads the version of the real build script', () => {
  assert.match(appVersionOf(readFileSync(new URL('../../app/build.gradle.kts', import.meta.url), 'utf8')), /^\d+\.\d+\.\d+/);
});
