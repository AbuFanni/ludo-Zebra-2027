package View;

/**
 * Tells on which side a text starts, by its first letter: an English question reads from the
 * left and a Hebrew one from the right. The question bank holds both, so the wizard checks each
 * text instead of using one direction for all.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, US-11 (FR-68, FR-69)
 */
final class TextDirection {

    private TextDirection() {
    }

    /**
     * @param noLetters the answer for a text with no letters at all, like "3" or an empty field
     * @return true when the first letter of the text is written left to right
     */
    static boolean startsLeftToRight(String text, boolean noLetters) {
        for (int i = 0; i < text.length(); i++) {
            byte direction = Character.getDirectionality(text.charAt(i));
            if (direction == Character.DIRECTIONALITY_LEFT_TO_RIGHT) {
                return true;
            }
            if (direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT) {
                return false;
            }
        }
        return noLetters;
    }
}
