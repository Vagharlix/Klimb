// Dit au workflow Release s'il y a une version à publier, et laquelle.
import { execFileSync } from 'node:child_process';
import { readFileSync, readdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const NOTES = /^(\d+)\.(\d+)\.(\d+)(-[\w.]+)?\.md$/;

/**
 * La version de build.gradle.kts est publiée quand ses notes existent et que son tag n'existe pas encore.
 * Des notes sans tag pour une autre version trahissent un oubli : mieux vaut échouer que de ne rien publier en silence.
 */
export function releaseOf({ appVersion, noteFiles, tags }) {
  const pending = noteFiles.filter((f) => NOTES.test(f)).map((f) => f.slice(0, -3)).filter((v) => !tags.includes(`v${v}`));
  const stray = pending.filter((v) => v !== appVersion);
  if (stray.length) throw new Error(`docs/releases has notes for ${stray.join(', ')} but appVersion is ${appVersion}`);
  return { publish: pending.length > 0, version: appVersion, prerelease: appVersion.includes('-') };
}

export function appVersionOf(gradle) {
  const version = gradle.match(/^val appVersion = "([^"]+)"/m)?.[1];
  if (!version) throw new Error('appVersion not found in app/build.gradle.kts');
  return version;
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const result = releaseOf({
    appVersion: appVersionOf(readFileSync('app/build.gradle.kts', 'utf8')),
    noteFiles: readdirSync('docs/releases'),
    tags: execFileSync('git', ['tag', '--list'], { encoding: 'utf8' }).split('\n'),
  });
  for (const [key, value] of Object.entries(result)) console.log(`${key}=${value}`);
}
