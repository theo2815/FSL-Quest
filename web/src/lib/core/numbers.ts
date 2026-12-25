// Every number of shared/rules/numbers.json, and no other field. A rule reads its numbers from here.
export type Numbers = {
	version: number;
	stars: { one: number; two: number; three: number };
	quizGate: number;
	finalQuestPass: number;
	points: { quizAnswer: number; cameraItem: number };
	quizSize: { quick: number; challenge: { min: number; max: number }; finalQuest: { min: number; max: number }; finalQuestCamera: number };
	quizBuild: { watchPickOptions: number; matchPairs: number; matchOneIn: number };
	challenge: { closeCallPercent: number };
	// syncItems, syncBytes, progressRows and personNameChars are proposed until confirmed by the owner (S4-08).
	limits: { nameChars: number; noteChars: number; lastMinuteSeconds: number; syncItems: number; syncBytes: number; progressRows: number; personNameChars: number };
	tries: { base: number; demoReplay: boolean; more: number };
	practice: { setSize: number; mistakesKept: number };
	unlock: { starsToOpenOtherCards: number };
	badges: { cameraProSigns: number };
	signCheck: { loadLimitSeconds: number; firstLoadLimitSeconds: number; tryWindowSeconds: number; cameraOffWithinMs: number; tooDarkBelow: number; edgeMargin: number; tooFarBelow: number };
};
