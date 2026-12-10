package io.evesrealm.storagesorter;

record ChestSpace(long doubles, long singles) {
    private static final int SINGLE_SLOTS = 27;
    private static final int DOUBLE_SLOTS = 54;

    static ChestSpace forSlots(long slots) {
        long remainder = slots % DOUBLE_SLOTS;
        return new ChestSpace(slots / DOUBLE_SLOTS + (remainder > SINGLE_SLOTS ? 1 : 0),
            remainder > 0 && remainder <= SINGLE_SLOTS ? 1 : 0);
    }
}
