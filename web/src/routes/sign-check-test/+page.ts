import { error } from '@sveltejs/kit';
import { buildKind } from '#lib/data/buildKind.ts';

// In a normal build this address has no built page, and opening it says "not found" like any unknown address.
const normal = buildKind() === 'normal';
export const prerender = !normal;
export function load() {
	if (normal) error(404);
}
