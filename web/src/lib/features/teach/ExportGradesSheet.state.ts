export type ExportGradesState = {
	/**
	 * ready: the personal-data reminder first, what the file holds, "Download" (FR-114, FR-115); no-students: nothing to
	 * export, so "Download" is off and says what to do first; offline: the file is made from the server's results, so
	 * "Download" is off and says why (FR-125). The reminder still comes first.
	 */
	status: 'ready' | 'no-students' | 'offline';
	/** The file's name, shown while ready (audit L1115). The code that makes the file names it. */
	file?: string;
};

export type ExportGradesEvents = {
	/** "Download" the .xlsx (FR-114). Only an event here: no file is made. */
	onDownload: () => void;
	/** "Cancel", Esc, the back gesture or a tap outside: the safe choice. */
	onCancel: () => void;
};
