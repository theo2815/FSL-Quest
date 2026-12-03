import { describe, expect, it } from 'vitest';
import { MAP_FILES, islandArt, mapFile } from './map.ts';

describe('the map set', () => {
	it('gives each lesson its island in route order, and repeats it past the last one (D17-3)', () => {
		expect([1, 2, 6].map(n => islandArt('fsl-alphabet', n))).toEqual([
			'fsl-alphabet/stepping-stone-islet.svg',
			'fsl-alphabet/windbent-palm.svg',
			'fsl-alphabet/gathering-tree.svg'
		]);
		expect(islandArt('fsl-alphabet', 7)).toBe('fsl-alphabet/stepping-stone-islet.svg');
		expect(islandArt('everyday-fsl', 5)).toBe('everyday-fsl/welcome-jetty.svg');
	});

	it('finds every manifest file by its name, and refuses a name it does not hold', () => {
		for (const name of Object.keys(MAP_FILES)) expect(mapFile(name)).toBeTruthy();
		expect(() => mapFile('island-open.svg')).toThrow();
		expect(() => islandArt('no-such-course', 1)).toThrow();
	});
});
