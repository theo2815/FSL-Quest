// Where a point of the camera picture lands in its box (LH-5, F-468). The video uses `object-fit: cover`: the picture is
// scaled to fill the box and the overflow is cut off evenly on two sides, so a point at (x, y), as shares of the whole
// picture, is not at (x * boxW, y * boxH). aspect is the picture's width / height, as every HandFrame carries it.
export function coverPoint(x: number, y: number, aspect: number, boxW: number, boxH: number): [number, number] {
	const wide = aspect > boxW / boxH;
	const w = wide ? boxH * aspect : boxW;
	const h = wide ? boxH : boxW / aspect;
	return [(boxW - w) / 2 + x * w, (boxH - h) / 2 + y * h];
}
