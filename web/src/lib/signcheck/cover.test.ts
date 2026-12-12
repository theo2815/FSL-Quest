import { describe, expect, it } from 'vitest';
import { coverPoint } from './cover.ts';

const near = ([x, y]: [number, number], [ex, ey]: [number, number]) => {
	expect(x).toBeCloseTo(ex, 6);
	expect(y).toBeCloseTo(ey, 6);
};

describe('coverPoint (F-468): undoes object-fit: cover', () => {
	it('a 4:3 picture in a 4:3 box fills it exactly', () => {
		near(coverPoint(0, 0, 4 / 3, 400, 300), [0, 0]);
		near(coverPoint(0.5, 0.5, 4 / 3, 400, 300), [200, 150]);
		near(coverPoint(1, 1, 4 / 3, 400, 300), [400, 300]);
	});

	it('a wide 16:9 picture in a 4:3 box is cropped left and right', () => {
		// Drawn 300 tall and 533.33 wide, so 66.67 hangs off each side.
		near(coverPoint(0, 0.5, 16 / 9, 400, 300), [-200 / 3, 150]);
		near(coverPoint(0.5, 0, 16 / 9, 400, 300), [200, 0]);
		near(coverPoint(1, 1, 16 / 9, 400, 300), [400 + 200 / 3, 300]);
	});

	it('a portrait 3:4 picture in a 4:3 box is cropped top and bottom', () => {
		// Drawn 400 wide and 533.33 tall, so 116.67 hangs off the top and the bottom.
		near(coverPoint(0.5, 0, 3 / 4, 400, 300), [200, -350 / 3]);
		near(coverPoint(1, 0.5, 3 / 4, 400, 300), [400, 150]);
	});

	it('a 4:3 picture in a taller box (large text) is cropped left and right', () => {
		// Box 400 x 400: drawn 400 tall and 533.33 wide.
		near(coverPoint(0, 0, 4 / 3, 400, 400), [-200 / 3, 0]);
		near(coverPoint(0.5, 0.5, 4 / 3, 400, 400), [200, 200]);
	});

	it('a portrait picture in a taller box is cropped by the box shape it overflows', () => {
		// Box 300 x 500 (0.6) and picture 0.75: wider than the box, so drawn 500 tall and 375 wide.
		near(coverPoint(0, 0, 3 / 4, 300, 500), [-37.5, 0]);
		near(coverPoint(1, 1, 3 / 4, 300, 500), [337.5, 500]);
	});
});
