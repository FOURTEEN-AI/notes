package de.fourteen.notes.domain;

/** Throwaway, never merged: shows that `build` is red on a null and on a missing case. */
final class Throwaway {

    private Throwaway() {}

    /** A null where none is declared. */
    static String nothing() {
        return null;
    }

    /** A switch without a case for every value of IdeaStatus. */
    static int code(IdeaStatus status) {
        switch (status) {
            case REFINING:
                return 1;
        }
        return 0;
    }
}
