import type { Header } from './main.ts';

export type CameraPermissionState = {
	header: Header;
};

export type CameraPermissionEvents = {
	onClose: () => void;
	/** "Turn on the camera": the app asks the phone or the browser for the camera, here and nowhere else (FR-46). */
	onTurnOn: () => void;
	/** "Skip for now" (FR-45). */
	onSkip: () => void;
};
