// Which checker file this build judges with: its version, and the hash in its address, so two files of one version differ.
import models from 'virtual:fslq-models';
import { version } from '#shared/models/checker.json';

export const CHECKER_FILE = `version ${version} (${/\.([0-9a-f]{12})\.json$/.exec(models.checker)?.[1] ?? 'no file'})`;
