package mega.privacy.android.data.model;

public class MegaPreferences {

    private final String firstTime;
    private final String storageAskAlways;
    private final String storageDownloadLocation;
    private final String preferredViewList;
    private final String preferredSortCloud;
    private final String preferredSortCameraUpload;
    private final String preferredSortOthers;

    public MegaPreferences(String firstTime, String storageAskAlways,
                    String storageDownloadLocation, String preferredViewList,
                    String preferredSortCloud, String preferredSortOthers,
                    String preferredSortCameraUpload) {
        this.firstTime = firstTime;
        this.storageAskAlways = storageAskAlways;
        this.storageDownloadLocation = storageDownloadLocation;
        this.preferredViewList = preferredViewList;
        this.preferredSortCloud = preferredSortCloud;
        this.preferredSortOthers = preferredSortOthers;
        this.preferredSortCameraUpload = preferredSortCameraUpload;
    }

    public String getFirstTime() {
        return firstTime;
    }

    public String getStorageAskAlways() {
        return storageAskAlways;
    }

    public String getStorageDownloadLocation() {
        return storageDownloadLocation;
    }

    public String getPreferredSortCameraUpload() {
        return preferredSortCameraUpload;
    }

    public String getPreferredViewList() {
        return preferredViewList;
    }

    public String getPreferredSortCloud() {
        return preferredSortCloud;
    }

    public String getPreferredSortOthers() {
        return preferredSortOthers;
    }
}
