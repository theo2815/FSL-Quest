import Dexie, { type Table } from 'dexie';

/** A row as IndexedDB gives it back: anyone can edit it in the browser's tools, so store.ts checks its shape on read. */
export type Row = Record<string, unknown>;

/** The device database (vault _project/architecture/data-model.md, the device part): five stores, each by its key. */
export class FslDb extends Dexie {
	declare settings: Table<Row, string>;
	declare best: Table<Row, string>;
	declare run: Table<Row, string>;
	declare notes: Table<Row, string>;
	declare badges: Table<Row, string>;

	constructor(name = 'fsl-quest') {
		super(name);
		this.version(1).stores({ settings: 'key', best: 'id', run: 'planId', notes: 'sign', badges: 'id' });
	}
}
