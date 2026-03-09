package com.manageengine.ads.fw.authentication.smartcard;

public interface SmartCardConstants {
   String SMART_CARD_DETAILS = "ADSSmartCardDetails";
   String SMART_CARD_VS_DOMAIN_DETAILS = "ADSSmartCardVsDomain";
   String SMARTCARD_ID = "SMARTCARD_ID";
   String CERTIFICATE_NAME = "CERTIFICATE_NAME";
   String CERTIFICATE_FILE_NAME = "CERTIFICATE_FILE_NAME";
   String ALIAS_NAME = "ALIAS_NAME";
   String CA_NAME = "CA_DN";
   String EXPIRES_ON = "EXPIRES_ON";
   String CRETIFICATE_MAPPING_ATTRIBUTE = "CRETIFICATE_MAPPING_ATTRIBUTE";
   String AD_MAPPING_ATTRIBUTE = "AD_MAPPING_ATTRIBUTE";
   String OCSP_SERVER_NAME = "OCSP_SERVER_NAME";
   String OCSP_SERVER_PORT = "OCSP_SERVER_PORT";
   String IS_ENABLED = "IS_ENABLED";
   String LINKED_DOMAINS = "LINKED_DOMAINS";
   String DOMAIN_NAME = "DOMAIN_NAME";
   String DOMAIN_DNS_NAME = "DOMAIN_DNS_NAME";
   String IS_PARENT_PRODUCT = "IS_PARENT_PRODUCT";
   String SMARTCARD_PRODUCTS = "SMARTCARD_PRODUCTS";
   String EXPIRES_ON_TIME = "EXPIRES_ON_TIME";
   String DEFAULT_MAPPING_ATTIBIUTES_IN_CERTIFICATE = "SAN.OtherName";
   String DEFAULT_MAPPING_ATTIBIUTES_IN_AD = "userPrincipalName";
   String FEATURE_NAME = "SMARTCARD_AUTHENTICATION";
   String[] MAPPING_ATTIBIUTES_IN_CERTIFICATE = new String[]{
      "SAN.OtherName", "SAN.RFC822Name", "SAN.DNSName", "SAN.DirName", "SAN.URI", "emailaddress", "DN", "CommonName"
   };
   String[] MAPPING_ATTIBIUTES_IN_AD = new String[]{
      "userPrincipalName",
      "sAMAccountName",
      "distinguishedName",
      "mail",
      "mobile",
      "name",
      "displayName",
      "givenName",
      "objectGUID",
      "objectSid",
      "cn",
      "employeeID",
      "employeeNumber"
   };
   String[] SMART_CARD_ALERTS = new String[]{
      "ads_admin_smartcard_please_import_root_ca_certificate",
      "ads_admin_smartcard_please_select_a_valid_certificate",
      "ads_admin_smartcard_please_enter_certificate_mapping_attribute",
      "ads_admin_smartcard_please_enter_ad_mapping_attribute",
      "ads_admin_smartcard_please_alert_are_you_sure_want_to_delete_ca",
      "ads_admin_smartcard_please_select_linked_domains",
      "ads_admin_smartcard_please_enter_ocspServerName",
      "ads_admin_smartcard_please_enter_ocspServerPort",
      "ads_admin_smartcard_please_enter_valid_port",
      "ads_smartcard_disabling_tohttp_will_disable_smart_card_logon_also"
   };
}
