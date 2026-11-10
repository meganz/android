package mega.privacy.android.data.model;

import timber.log.Timber;

public class MegaPreferences {

    private final String firstTime;
    private final String camSyncWifi;
    private final String camSyncEnabled;
    private final String camSyncHandle;
    private final String camSyncLocalPath;
    private final String camSyncFileUpload;
    private final String storageAskAlways;
    private final String storageDownloadLocation;
    private final String secondaryMediaFolderEnabled;
    private final String localPathSecondaryFolder;
    private final String megaHandleSecondaryFolder;
    private final String keepFileNames;
    private final String preferredViewList;
    private final String uriExternalSDCard;
    private final String cameraFolderExternalSDCard;
    private final String preferredSortCloud;
    private final String preferredSortCameraUpload;
    private final String preferredSortOthers;
    private String uploadVideoQuality;
    private final String conversionOnCharging;
    private final String removeGPS;
    private final String chargingOnSize;
    private final String isAutoPlayEnabled;

    public MegaPreferences(String firstTime, String camSyncWifi, String camSyncEnabled,
                    String camSyncHandle, String camSyncLocalPath, String camSyncFileUpload,
                    String storageAskAlways, String storageDownloadLocation,
                    String secondaryMediaFolderEnabled, String localPathSecondaryFolder,
                    String megaHandleSecondaryFolder, String keepFileNames,
                    String preferredViewList, String uriExternalSDCard,
                    String cameraFolderExternalSDCard, String preferredSortCloud,
                    String preferredSortOthers, String uploadVideoQuality,
                    String conversionOnCharging, String chargingOnSize,
                    String isAutoPlayEnabled, String removeGPS,
                    String preferredSortCameraUpload) {
        this.firstTime = firstTime;
        this.camSyncWifi = camSyncWifi;
        this.camSyncEnabled = camSyncEnabled;
        this.camSyncHandle = camSyncHandle;
        this.camSyncLocalPath = camSyncLocalPath;
        this.camSyncFileUpload = camSyncFileUpload;
        this.storageAskAlways = storageAskAlways;
        this.storageDownloadLocation = storageDownloadLocation;
        this.secondaryMediaFolderEnabled = secondaryMediaFolderEnabled;
        this.localPathSecondaryFolder = localPathSecondaryFolder;
        this.megaHandleSecondaryFolder = megaHandleSecondaryFolder;
        this.keepFileNames = keepFileNames;
        this.preferredViewList = preferredViewList;
        this.uriExternalSDCard = uriExternalSDCard;
        this.cameraFolderExternalSDCard = cameraFolderExternalSDCard;
        this.preferredSortCloud = preferredSortCloud;
        this.preferredSortOthers = preferredSortOthers;
        this.uploadVideoQuality = uploadVideoQuality;
        this.conversionOnCharging = conversionOnCharging;
        this.chargingOnSize = chargingOnSize;
        this.isAutoPlayEnabled = isAutoPlayEnabled;
        this.removeGPS = removeGPS;
        this.preferredSortCameraUpload = preferredSortCameraUpload;
    }

    public String getFirstTime() {
        return firstTime;
    }

    public String getCamSyncEnabled() {
        return camSyncEnabled;
    }

    public String getCamSyncHandle() {
        return camSyncHandle;
    }

    public String getCamSyncLocalPath() {
        return camSyncLocalPath;
    }

    public String getCamSyncWifi() {
        return camSyncWifi;
    }

    public String getCamSyncFileUpload() {
        return camSyncFileUpload;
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

    public String getSecondaryMediaFolderEnabled() {
        return secondaryMediaFolderEnabled;
    }

    public String getLocalPathSecondaryFolder() {
        return localPathSecondaryFolder;
    }

    public String getMegaHandleSecondaryFolder() {
        Timber.d("getMegaHandleSecondaryFolder %s", megaHandleSecondaryFolder);
        return megaHandleSecondaryFolder;
    }

    public String getKeepFileNames() {
        return keepFileNames;
    }

    public String getPreferredViewList() {
        return preferredViewList;
    }

    public String getUriExternalSDCard() {
        return this.uriExternalSDCard;
    }

    public String getCameraFolderExternalSDCard() {
        return this.cameraFolderExternalSDCard;
    }

    public String getPreferredSortCloud() {
        return preferredSortCloud;
    }

    public String getPreferredSortOthers() {
        return preferredSortOthers;
    }

    public String getUploadVideoQuality() {
        return uploadVideoQuality;
    }

    public void setUploadVideoQuality(String uploadVideoQuality) {
        this.uploadVideoQuality = uploadVideoQuality;
    }

    public String getConversionOnCharging() {
        return conversionOnCharging;
    }

    public String getChargingOnSize() {
        return chargingOnSize;
    }

    public String getRemoveGPS() {
        return removeGPS;
    }

    public String getIsAutoPlayEnabled() {
        return isAutoPlayEnabled;
    }

    public boolean isAutoPlayEnabled() {
        return Boolean.parseBoolean(isAutoPlayEnabled);
    }
}
