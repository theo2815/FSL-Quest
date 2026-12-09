import { guardNetwork, type GuardScope } from './guard.ts';

guardNetwork(self as unknown as GuardScope, self.location.origin);
