package com.manageengine.idmf.fw.iamapps.server.saml;

import com.manageengine.idmf.fw.iamapps.server.IDMConstants;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.List;
import java.util.TimeZone;

public class SSOSAMLConstants extends IDMConstants {
   public static final String CONSUMER_SERVICE_URL = "AssertionConsumerServiceURL";
   public static final String AUDIENCE_RESTRICTION = "Audience";
   public static final String PROVIDER_NAME = "ProviderName";
   public static final String EMAIL_ID = "EMAIL_ID";
   public static final String AUTH_REQ_ID = "ID";
   public static final String SERVICE_URL = "SERVICE_URL";
   public static final String SAML_RESPONSE = "SAML_RESPONSE";
   public static final String SAML_REQUEST = "SAML_REQUEST";
   public static final String RELAY_STATE = "RELAY_STATE";
   public static final String SAML_SSO_LOGIN = "SAML_SSO_LOGIN";
   public static final String SAML_RESPONSE_ISSUER = "SAML_RESPONSE_ISSUER";
   public static final String RELAYSTATE = "RelayState";
   public static final String SAMLREQUEST = "SAMLRequest";
   public static final String CN_METHOD = "CN_METHOD";
   public static final String PUBLIC_KEY = "PUBLIC_KEY";
   public static final String PRIVATE_KEY = "PRIVATE_KEY";
   public static final String SAML_AUTHENTICATION_METHOD = "AUTHENTICATION_METHOD";
   public static final String SAML_CERT_VALIDITY = "SAML_CERT_VALIDITY";
   public static final String SESSION_NOTONORAFTER = "SAML_RESPONSE_SESSION_NOTONORAFTER";
   public static final String NAMEID_FORMAT = "NAMEID_FORMAT";
   public static final DateFormat SAML_DATE_FORMAT = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
   public static final String SAML_KEY_ALGORITHM = "RSA";
   public static final String SHA_1 = "SHA1";
   public static final String SHA_256 = "SHA256";
   public static final String SAML_URL = "SAML_URL";
   public static final String LOGOUT_URL = "LOGOUT_URL";
   public static final String ACS_URL = "ACS_URL";
   public static final String ENTITY_ID = "ENTITY_ID";
   public static final String SHA_METHOD = "SHA_METHOD";
   public static final String SIGNED_SAML_RESPONSE = "SIGNED_SAML_RESPONSE";
   public static final String SIGNED_SAML_ASSERTION = "SIGNED_SAML_ASSERTION";
   public static final String IS_IDP_INITIATED_FLOW = "IS_IDP_INITIATED_FLOW";
   public static final String CONFIG_IDENTIFIER = "CONFIG_IDENTIFIER";
   public static final String SAML_PUBLIC_KEY = "SAML_PUBLIC_KEY";
   public static final String SAML_PRIVATE_KEY = "SAML_PRIVATE_KEY";
   public static final String SAML_PUBLIC_CERT = "SAML_RSA_CERTIFICATE";
   public static final String SAML_PUBLIC_KEY256 = "SAML_PUBLIC_KEY_256";
   public static final String SAML_PRIVATE_KEY256 = "SAML_PRIVATE_KEY_256";
   public static final String SAML_PUBLIC_CERT256 = "SAML_RSA_CERTIFICATE_256";
   public static final String SAML_SHA_FINGERPRINT = "SAML_SHA_FINGERPRINT";
   public static final String SAML_SHA_FINGERPRINT_256 = "SAML_SHA_FINGERPRINT_256";
   public static final String IDP_LOGIN_URL = "IDP_LOGIN_URL";
   public static final String IDP_LOGOUT_URL = "IDP_LOGOUT_URL";
   public static final String IDP_ENTITY_ID = "IDP_ENTITY_ID";
   public static final String CERTIFICATE = "CERTIFICATE";
   public static final String CERTIFICATE_FINGERPRINT = "CERTIFICATE_FINGERPRINT";
   public static final String IS_CERTIFICATE_EXPIRED = "IS_CERTIFICATE_EXPIRED";
   public static final String CERTIFICATE_EXPIRY_DATE = "CERTIFICATE_EXPIRY_DATE";
   public static final String CERTIFICATE_EXPIRY_DATE_UNFORMATTED = "CERTIFICATE_EXPIRY_DATE_UNFORMATTED";
   public static final String METADATA = "METADATA";
   public static final String MODIFIED_BY = "MODIFIED_BY";
   public static final String[] SAML_CONFIG_PROPS = new String[]{
      "SAML_URL",
      "LOGOUT_URL",
      "ACS_URL",
      "RELAY_STATE",
      "ENTITY_ID",
      "SHA_METHOD",
      "SIGNED_SAML_RESPONSE",
      "IS_IDP_INITIATED_FLOW",
      "CONFIG_IDENTIFIER",
      "SAML_PUBLIC_KEY",
      "SAML_PRIVATE_KEY",
      "SAML_RSA_CERTIFICATE",
      "SAML_PUBLIC_KEY_256",
      "SAML_PRIVATE_KEY_256",
      "SAML_RSA_CERTIFICATE_256",
      "SAML_SHA_FINGERPRINT",
      "SAML_SHA_FINGERPRINT_256",
      "CN_METHOD",
      "NAMEID_FORMAT"
   };
   public static final String[] APP_CONFIG_PROPS = new String[]{
      "APP_ID", "APPLICATION_NAME", "DESCRIPTION", "SP_BIG_ICON", "SP_SMALL_ICON", "IS_ENABLED", "CREATION_TIME", "MODIFIED_TIME", "MODIFIED_BY"
   };
   public static final String[] SAML_EDITABLE_CONFIG_PROPS = new String[]{
      "SAML_URL",
      "LOGOUT_URL",
      "RELAY_STATE",
      "ACS_URL",
      "ENTITY_ID",
      "SHA_METHOD",
      "SIGNED_SAML_RESPONSE",
      "IS_IDP_INITIATED_FLOW",
      "CN_METHOD",
      "NAMEID_FORMAT"
   };
   public static final String[] SAML_DEFAULT_REPLACEABLE_PROPS = new String[]{"SAML_URL", "ACS_URL", "ENTITY_ID"};
   public static final String[] SAML_IDP_DETAILS_PROPS = new String[]{
      "IDP_LOGIN_URL", "IDP_LOGOUT_URL", "IDP_ENTITY_ID", "CERTIFICATE_FINGERPRINT", "CERTIFICATE", "METADATA", "IS_CERTIFICATE_EXPIRED"
   };
   public static final String IDM_SAML_CERT_DETAILS_TABLE = "IDMFSamlCertDetails";
   public static final String IDM_SAML_REQUEST_DATA_BUFFER_TABLE = "IDMFSAMLRequestDataBuffer";
   public static final Long IDP_CUSTOM_APP_ID = 10000L;
   public static final String ASSERTION_CONSUMER_SERVICE = "ASSERTION_CONSUMER_SERVICE";
   public static final String URL = "URL";
   public static final String ORDER = "ORDER";
   public static final String INDEX = "INDEX";
   public static final String IS_DEFAULT = "IS_DEFAULT";
   public static final String EXCLUDE_APP_FROM_ACS_VALIDATION = "EXCLUDE_APP_FROM_ACS_VALIDATION";
   public static final String SAML_RESP_ERROR_JSP_PATH = "SAML_RESP_ERROR_JSP_PATH";
   public static final String SAML_RESP_FORM_JSP_PATH = "SAML_RESP_FORM_JSP_PATH";
   public static final String ADDED_TIME = "ADDED_TIME";
   public static final String SAML_REQUEST_DATA = "SAML_REQUEST_DATA";
   public static final String SAML_REQ_ID = "SAML_REQ_ID";
   public static final String MODULE_NAME = "SAML";
   public static final String SAML_SSO_INTERNAL_END_POINT_URL = "/IDMSSOSAMLAuthenticator";
   public static final String IS_VALID_USER = "IS_VALID_USER";
   public static final String CERTIFICATE_PARAMS = "CERTIFICATE_PARAMS";
   public static final List<String> SUPPORTED_CN_METHODS = Arrays.asList(
      "http://www.w3.org/2001/10/xml-exc-c14n#WithComments",
      "http://www.w3.org/2001/10/xml-exc-c14n#",
      "http://www.w3.org/TR/2001/REC-xml-c14n-20010315#WithComments",
      "http://www.w3.org/TR/2001/REC-xml-c14n-20010315"
   );

   static {
      SAML_DATE_FORMAT.setTimeZone(TimeZone.getTimeZone("UTC"));
   }

   class NameSpace {
      public static final String SAMLP = "urn:oasis:names:tc:SAML:2.0:protocol";
      public static final String SAMLA = "urn:oasis:names:tc:SAML:2.0:assertion";
      public static final String DS = "http://www.w3.org/2000/09/xmldsig#";
      public static final String XENC = "http://www.w3.org/2001/04/xmlenc#";
   }
}
