package rw.rp.huye.elibrary.models;

public class OnboardingItem {
    private final String badgeText;
    private final String titleText;
    private final String descriptionText;
    private final int imageResId;

    public OnboardingItem(String badgeText, String titleText, String descriptionText, int imageResId) {
        this.badgeText = badgeText;
        this.titleText = titleText;
        this.descriptionText = descriptionText;
        this.imageResId = imageResId;
    }

    public String getBadgeText() {
        return badgeText;
    }

    public String getTitleText() {
        return titleText;
    }

    public String getDescriptionText() {
        return descriptionText;
    }

    public int getImageResId() {
        return imageResId;
    }
}