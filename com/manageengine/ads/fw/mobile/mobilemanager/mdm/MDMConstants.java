package com.manageengine.ads.fw.mobile.mobilemanager.mdm;

import com.manageengine.ads.fw.util.CommonUtil;
import java.io.File;
import java.util.logging.Logger;

public class MDMConstants {
   private static Logger out = Logger.getLogger(MDMConstants.class.getName());
   public static final String UNIQUEID_TABLE = "ADSMPMProperties";
   public static final String APP_TABLE = "ADSMPMApplications";
   public static final String USER_TABLE = "AaaLogin";
   public static final String NOTIFIED_TABLE = "ADSMPMNotifiedUsers";
   public static final String DEVICE_TABLE = "ADSMPMEnrolledDevices";
   public static final String DEVICE_VS_APP_TABLE = "ADSMPMDeviceVsApp";
   public static final String TASK_TABLE = "ADSMPMPendingTasks";
   public static final String AUDIT_TABLE = "ADSMPMTaskAuditing";
   public static final String APNS_INFO = "ADSMPMAPNsDetails";
   public static final String RESTRICTED_DEVICES_TABLE = "ADSMPMRestrictedDevices";
   public static final String USER_NAME = "NAME";
   public static final String LOGIN_ID = "LOGIN_ID";
   public static final String DOMAIN_NAME = "DOMAINNAME";
   public static final String OBJECT_GUID = "OBJECT_GUID";
   public static final String CSR_UNIQUE_ID = "CSR_UNIQUE_ID";
   public static final String MANAGED_APP_CONFIG = "MANAGED_APP_CONFIG";
   public static final String PORT = "PORT";
   public static final String DNS_NAME = "DNS_NAME";
   public static final String MDM_CERTS_DIR = System.getProperty("server.home") + File.separator + "MPM" + File.separator + "Certificates" + File.separator;
   public static final String MDM_CERTS_DIR_REL_PATH = ".." + File.separator + "MPM" + File.separator + "Certificates" + File.separator;
   public static final String CA_CERT_FILE = "certnew.cer";
   public static final String CSR_FILE = "identity.csr";
   public static final String PRIVATE_KEY_FILE = "identity.key";
   public static final String DER_CSR_FILE = "customer.der";
   public static final String PLIST_FILE = "VendorSignedCSR.plist";
   public static final String PEM_FILE = "MDM_ Zoho Corporation_Certificate.pem";
   public static final String P12_KEYSTORE_FILE = "PushCert.p12";
   public static final String PROFILE_FILE = "Enroll.mobileconfig";
   public static final String USER_PROFILE_FILE = "EnrollUser.mobileconfig";
   public static final String EXTERNEL_MDM_SUFFIX = "ExternalMDM";
   public static final String MPM_CREATOR_MODULE = "MDM";
   public static final String MPM_CREATOR_OWNER_NAME = "OWNER_NAME";
   public static final String MPM_CREATOR_APP_LINK_NAME = "APP_LINK_NAME";
   public static final String MPM_CREATOR_ORG_FORM_LINK_NAME = "ADSMPMOrganizationReg";
   public static final String MPM_CREATOR_ORG_REPORT_LINK_NAME = "ADSMPMOrganizationReg_Report";
   public static final String MPM_CREATOR_SERVER_RESPONSE = "MPMServerResponse";
   public static final String MPM_CREATOR_USER_REG_FORM_LINK_NAME = "ADSMPMUserReg";
   public static final String MPM_CREATOR_USER_REG_REPORT_LINK_NAME = "ADSMPMUserReg_Report";
   public static final String MPM_CREATOR_USER_AUTH_FORM_LINK_NAME = "ADSMPMUserAuth";
   public static final String MPM_CREATOR_USER_AUTH_REPORT_LINK_NAME = "ADSMPMUserAuth_Report";
   public static final String MPM_CREATOR_STATUS_FORM_LINK_NAME = "ADSMPMStatusCheck";
   public static final String MPM_CREATOR_STATUS_REPORT_LINK_NAME = "ADSMPMStatusCheck_Report";
   public static final String MPM_CREATOR_APP_INSTALL_FORM_LINK_NAME = "ADSMPMAppInstallation";
   public static final String MPM_CREATOR_APP_INSTALL_REPORT_LINK_NAME = "ADSMPMAppInstallation_Report";
   public static final String MPM_CREATOR_APP_CSR_SIGN_FORM_LINK_NAME = "ADSMPMAutoCSRSign";
   public static final String MPM_CREATOR_APP_CSR_SIGN_REPORT_LINK_NAME = "ADSMPMAutoCSRSign_Report";
   public static final String MPM_ENROLLMENT_STATUS = "EnrollmentStatus";
   public static final String MPM_INSTALLATION_STATUS = "InstallationStatus";
   public static final String MPM_SYNC_APP_STATUS = "SyncAppStatus";
   public static final String MPM_CREATOR_MODULE_AUTO_CSR_SIGN = "MPM_AUTO_CSR_SIGN";
   public static final String MPM_CREATOR_MODULE_ORG_REG = "MPM_ORG_REG";
   public static final String MPM_CREATOR_MODULE_USER_REG = "MPM_USER_REG";
   public static final String MPM_CREATOR_MODULE_APP_INSTALL = "MPM_APP_INSTALL";
   public static final String MPM_CREATOR_MODULE_DEVICE_STATUS_CHECK = "MPM_DEVICE_STATUS_CHECK";
   public static final String MPM_CREATOR_MODULE_USER_AUTH = "MPM_USER_AUTH";
   public static final String MDM_CERTIFICATE_DIR = CommonUtil.getProductParamValue("MDM_CERTIFICATE_DIR", "MDMcertificates");

   public static enum MPM_CONFIGURATION_TYPE {
      EXTERNAL_MPM,
      IN_BUILT_MPM;
   }
}
