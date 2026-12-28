package com.careeros.careeros_backend.service;

/** Shared local-only owner serialization across primary and additional PDF writes.
 * Not a distributed transaction or erasure fence. */
final class ResumeMutationLocks {
    private static final Object[] LOCKS=new Object[64];
    static { java.util.Arrays.setAll(LOCKS,i->new Object()); }
    private ResumeMutationLocks(){}
    static Object lock(String owner){return LOCKS[Math.floorMod(owner.hashCode(),LOCKS.length)];}
}
