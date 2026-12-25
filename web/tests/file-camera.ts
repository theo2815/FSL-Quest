// The camera of every browser test: Chrome's fake camera playing a file, plain grey, 640 by 480, 30 frames a second,
// looped. Without the file, Chrome's capture service crashes on some laptops and the camera ends by itself (27 of 46
// launches on one, 17 of them with none of our code; 0 of 55 with a file, camera-feed-stall).
import { existsSync, renameSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const GREY = join(tmpdir(), 'fslq-grey-camera.y4m');
if (!existsSync(GREY)) {
	const frame = [Buffer.from('FRAME\n'), Buffer.alloc(640 * 480 * 1.5, 128)];
	// Written beside it and then renamed, so a browser never opens half a file.
	const half = `${GREY}.${process.pid}`;
	writeFileSync(half, Buffer.concat([Buffer.from('YUV4MPEG2 W640 H480 F30:1 Ip A1:1 C420\n'), ...frame, ...frame, ...frame]));
	try {
		renameSync(half, GREY);
	} catch (e) {
		// Windows refuses when another run's browser has the file open already: that one is as good.
		rmSync(half, { force: true });
		if (!existsSync(GREY)) throw e;
	}
}

export const FILE_CAMERA = ['--use-fake-device-for-media-stream', `--use-file-for-fake-video-capture=${GREY}`];
