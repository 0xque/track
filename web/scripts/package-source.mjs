import { execFileSync } from 'node:child_process';
import { resolve } from 'node:path';
import { mkdirSync, rmSync } from 'node:fs';

const artifact = resolve('public/track-source.tar.gz');
const external = process.env.TRACK_SOURCE_URL;
if (external) {
  const dest = new URL(external);
  if (dest.protocol !== 'https:' || dest.username || dest.password) {
    throw new Error('TRACK_SOURCE_URL must be a credential-free HTTPS corresponding-source URL');
  }
  rmSync(artifact, { force: true });
  console.log('Using the configured corresponding-source URL.');
} else {
  const git = (...args) => execFileSync('git', args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'] }).trim();
  let root;
  try {
    root = git('rev-parse', '--show-toplevel');
  } catch {
    throw Error('Build from a clean Git checkout or set TRACK_SOURCE_URL to the exact corresponding source.');
  }
  if (git('-C', root, 'status', '--porcelain', '--untracked-files=normal', '--', 'web', 'LICENSE', 'README.md')) {
    throw Error('Commit changes before baking a source archive, or configure TRACK_SOURCE_URL with the matching source.');
  }
  mkdirSync(resolve('public'), { recursive: true });
  git('-C', root, 'archive', '--format=tar.gz', '--prefix=track/', '-o', artifact, 'HEAD');
  console.log('Packaged exact tracked source for the web footer.');
}
