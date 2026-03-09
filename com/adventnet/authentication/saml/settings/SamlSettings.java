package com.adventnet.authentication.saml.settings;

import com.adventnet.authentication.saml.util.SamlUtil;
import java.net.MalformedURLException;
import java.net.URL;
import java.security.PrivateKey;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;

public class SamlSettings {
   private static final Logger LOGGER = Logger.getLogger(SamlSettings.class.getName());
   private String spEntityId = "me.com";
   private URL spAssertionConsumerServiceUrl = null;
   private String spAssertionConsumerServiceBinding = "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST";
   private URL spSingleLogoutServiceUrl = null;
   private String spSingleLogoutServiceBinding = "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST";
   private X509Certificate spX509cert = null;
   private PrivateKey spPrivateKey = null;
   private String idpNameIDFormat = "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified";
   private String idpNameIDAttribute = null;
   private String idpEntityId = "";
   private URL idpSingleSignOnServiceUrl = null;
   private URL idpSingleLogoutServiceUrl = null;
   private URL idpSingleLogoutServiceResponseUrl = null;
   private X509Certificate idpx509cert = null;
   private Boolean authnRequestsSigned = false;
   private Boolean logoutRequestSigned = false;
   private Boolean logoutResponseSigned = false;
   private Boolean validateLogoutRequestSignature = true;
   private Boolean validateLogoutResponseSignature = true;
   private String signatureAlgorithm = "http://www.w3.org/2000/09/xmldsig#rsa-sha1";
   private Boolean allPropertiesLoaded = false;
   private Properties prop = new Properties();
   private String idpAuthnRequestBinding = "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST";
   private String idpSingleLogoutServiceBinding = "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST";

   public SamlSettings(Properties props) {
      this.prop = props;
      this.loadSpSetting();
      this.loadIdpSetting();
      this.finishedLoadingProps(true);
   }

   public final String getSpEntityId() {
      return this.spEntityId;
   }

   public final URL getSpAssertionConsumerServiceUrl() {
      return this.spAssertionConsumerServiceUrl;
   }

   public final String getSpAssertionConsumerServiceBinding() {
      return this.spAssertionConsumerServiceBinding;
   }

   public final URL getSpSingleLogoutServiceUrl() {
      return this.spSingleLogoutServiceUrl;
   }

   public final String getSpSingleLogoutServiceBinding() {
      return this.spSingleLogoutServiceBinding;
   }

   public final String getIdpNameIDFormat() {
      return this.idpNameIDFormat;
   }

   public final String getIdpNameIDAttribute() {
      return this.idpNameIDAttribute;
   }

   public final X509Certificate getSPcert() {
      return this.spX509cert;
   }

   public final PrivateKey getSPkey() {
      return this.spPrivateKey;
   }

   public final String getIdpEntityId() {
      return this.idpEntityId;
   }

   public final URL getIdpSingleSignOnServiceUrl() {
      return this.idpSingleSignOnServiceUrl;
   }

   public final URL getIdpSingleLogoutServiceUrl() {
      return this.idpSingleLogoutServiceUrl;
   }

   public final URL getIdpSingleLogoutServiceResponseUrl() {
      return this.idpSingleLogoutServiceResponseUrl == null ? this.getIdpSingleLogoutServiceUrl() : this.idpSingleLogoutServiceResponseUrl;
   }

   public final X509Certificate getIdpx509cert() {
      return this.idpx509cert;
   }

   public Boolean getAuthnRequestsSigned() {
      return this.authnRequestsSigned;
   }

   public Boolean getLogoutRequestSigned() {
      return this.logoutRequestSigned;
   }

   public Boolean getLogoutResponseSigned() {
      return this.logoutResponseSigned;
   }

   public Boolean validateLogoutRequestSignature() {
      return this.validateLogoutRequestSignature;
   }

   public Boolean validateLogoutResponseSignature() {
      return this.validateLogoutResponseSignature;
   }

   public String getSignatureAlgorithm() {
      return this.signatureAlgorithm;
   }

   public Boolean arePropsLoaded() {
      return this.allPropertiesLoaded;
   }

   public final void setIdpEntityId(String idpEntityId) {
      this.idpEntityId = idpEntityId;
   }

   public void setAuthnRequestsSigned(Boolean authnRequestsSigned) {
      this.authnRequestsSigned = authnRequestsSigned;
   }

   private void setSignatureAlgorithm(String signatureAlgorithm) {
      switch (signatureAlgorithm) {
         case "DSA_SHA1":
            this.signatureAlgorithm = "http://www.w3.org/2000/09/xmldsig#dsa-sha1";
            break;
         case "RSA_SHA1":
            this.signatureAlgorithm = "http://www.w3.org/2000/09/xmldsig#rsa-sha1";
            break;
         case "RSA_SHA256":
            this.signatureAlgorithm = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256";
            break;
         case "RSA_SHA384":
            this.signatureAlgorithm = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha384";
            break;
         case "RSA_SHA512":
            this.signatureAlgorithm = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha512";
      }

      if (this.signatureAlgorithm != null && this.signatureAlgorithm.equals("")) {
         this.signatureAlgorithm = "http://www.w3.org/2000/09/xmldsig#rsa-sha1";
      }
   }

   void finishedLoadingProps(boolean allPropertiesLoaded) {
      this.allPropertiesLoaded = allPropertiesLoaded;
   }

   public List<String> checkSettings() {
      List<String> errors = new ArrayList<>(this.checkSPSettings());
      errors.addAll(this.checkIdPSettings());
      return errors;
   }

   private List<String> checkIdPSettings() {
      List<String> errors = new ArrayList<>();
      if (!this.checkRequired(this.getIdpSingleSignOnServiceUrl())) {
         String errorMsg = "idp_sso_url_invalid";
         errors.add(errorMsg);
         LOGGER.severe(errorMsg);
      }

      if (this.getIdpx509cert() == null) {
         String errorMsg = "idp_cert_not_found_and_required";
         errors.add(errorMsg);
         LOGGER.severe(errorMsg);
      }

      if (!this.getIdpSingleLogoutServiceBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")
         && !this.getIdpSingleLogoutServiceBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect")) {
         String errorMsg = "HTTP Post binding and redirect binding alone are supported for logout request and response";
         errors.add(errorMsg);
         LOGGER.log(Level.SEVERE, errorMsg);
      }

      if (!this.getIdpAuthnRequestBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")
         && !this.getIdpAuthnRequestBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect")) {
         String errorMsg = "HTTP Post binding and redirect binding alone are supported for AuthnRequest";
         errors.add(errorMsg);
         LOGGER.log(Level.SEVERE, errorMsg);
      }

      return errors;
   }

   private List<String> checkSPSettings() {
      List<String> errors = new ArrayList<>();
      if (!this.checkRequired(this.getSpEntityId())) {
         String errorMsg = "sp_entityId_not_found";
         errors.add(errorMsg);
         LOGGER.severe(errorMsg);
      }

      if (!this.checkRequired(this.getSpAssertionConsumerServiceUrl())) {
         String errorMsg = "sp_acs_url_not_found";
         errors.add(errorMsg);
         LOGGER.severe(errorMsg);
      }

      if ((this.getAuthnRequestsSigned() || this.getLogoutRequestSigned() || this.getLogoutResponseSigned()) && !this.checkSPCerts()) {
         String errorMsg = "sp_cert_not_found_and_required";
         errors.add(errorMsg);
         LOGGER.severe(errorMsg);
      }

      return errors;
   }

   private boolean checkSPCerts() {
      X509Certificate cert = this.getSPcert();
      PrivateKey pKey = this.getSPkey();
      return cert != null && pKey != null;
   }

   private boolean checkRequired(Object value) {
      return value == null ? false : !(value instanceof String) || !((String)value).isEmpty();
   }

   private Boolean loadBooleanProperty(String propertyKey) {
      String booleanPropValue = this.prop.getProperty(propertyKey);
      return booleanPropValue != null ? Boolean.parseBoolean(booleanPropValue.trim()) : null;
   }

   private void loadIdpSetting() {
      URL idpSingleSignOnServiceUrl = this.loadURLProperty("saml.idp.single_sign_on_service.url");
      if (idpSingleSignOnServiceUrl != null) {
         this.idpSingleSignOnServiceUrl = idpSingleSignOnServiceUrl;
      }

      URL idpSingleLogoutServiceUrl = this.loadURLProperty("saml.idp.single_logout_service.url");
      if (idpSingleLogoutServiceUrl != null) {
         this.idpSingleLogoutServiceUrl = idpSingleLogoutServiceUrl;
      }

      URL idpSingleLogoutServiceResponseUrl = this.loadURLProperty("saml.idp.single_logout_service.response.url");
      if (idpSingleLogoutServiceResponseUrl != null) {
         this.idpSingleLogoutServiceResponseUrl = idpSingleLogoutServiceResponseUrl;
      }

      X509Certificate idpX509cert = this.loadCertificateFromProp("saml.idp.x509cert");
      if (idpX509cert != null) {
         this.idpx509cert = idpX509cert;
      }

      String signatureAlgorithm = this.loadStringProperty("saml.security.signature_algorithm");
      if (signatureAlgorithm != null && !signatureAlgorithm.isEmpty()) {
         this.setSignatureAlgorithm(signatureAlgorithm);
      }

      Boolean logoutRequestSigned = this.loadBooleanProperty("saml.security.logoutrequest_signed");
      if (logoutRequestSigned != null) {
         this.logoutRequestSigned = logoutRequestSigned;
      }

      Boolean logoutResponseSigned = this.loadBooleanProperty("saml.security.logoutresponse_signed");
      if (logoutResponseSigned != null) {
         this.logoutResponseSigned = logoutResponseSigned;
      }

      String idpEntityId = this.loadStringProperty("saml.idp.entityid");
      if (idpEntityId != null && !idpEntityId.isEmpty()) {
         this.idpEntityId = idpEntityId;
      }

      Boolean validate_signedLogoutRequest = this.loadBooleanProperty("saml.security.validate_signed_logoutrequest");
      if (validate_signedLogoutRequest != null) {
         this.validateLogoutRequestSignature = validate_signedLogoutRequest;
      }

      Boolean validate_signedLogoutResponse = this.loadBooleanProperty("saml.security.validate_signed_logoutresponse");
      if (validate_signedLogoutResponse != null) {
         this.validateLogoutResponseSignature = validate_signedLogoutResponse;
      }

      String idpNameIDFormat = this.loadStringProperty("saml.idp.nameidformat");
      if (idpNameIDFormat != null && !idpNameIDFormat.isEmpty()) {
         this.idpNameIDFormat = idpNameIDFormat;
      }

      String idpNameID = this.loadStringProperty("saml.idp.nameid");
      if (StringUtils.isNotEmpty(idpNameID)) {
         this.idpNameIDAttribute = idpNameID;
      }

      String idpAuthRequestBinding = this.loadStringProperty("saml.idp.single_sign_on_service.binding");
      if (StringUtils.isNotEmpty(idpAuthRequestBinding)) {
         this.idpAuthnRequestBinding = idpAuthRequestBinding;
      }

      String idpLogoutBinding = this.loadStringProperty("saml.idp.single_logout_service.binding");
      if (StringUtils.isNotEmpty(idpLogoutBinding)) {
         this.idpSingleLogoutServiceBinding = idpLogoutBinding;
      }
   }

   private void loadSpSetting() {
      String spEntityID = this.loadStringProperty("saml.sp.entityid");
      if (spEntityID != null) {
         this.spEntityId = spEntityID;
      }

      URL assertionConsumerServiceUrl = this.loadURLProperty("saml.sp.assertion_consumer_service.url");
      if (assertionConsumerServiceUrl != null) {
         this.spAssertionConsumerServiceUrl = assertionConsumerServiceUrl;
      }

      String spAssertionConsumerServiceBinding = this.loadStringProperty("saml.sp.assertion_consumer_service.binding");
      if (spAssertionConsumerServiceBinding != null) {
         this.spAssertionConsumerServiceBinding = spAssertionConsumerServiceBinding;
      }

      URL spSingleLogoutServiceUrl = this.loadURLProperty("saml.sp.single_logout_service.url");
      if (spSingleLogoutServiceUrl != null) {
         this.spSingleLogoutServiceUrl = spSingleLogoutServiceUrl;
      }

      String spSingleLogoutServiceBinding = this.loadStringProperty("saml.sp.single_logout_service.binding");
      if (spSingleLogoutServiceBinding != null) {
         this.spSingleLogoutServiceBinding = spSingleLogoutServiceBinding;
      }

      X509Certificate spX509cert = this.loadCertificateFromProp("saml.sp.x509cert");
      if (spX509cert != null) {
         this.spX509cert = spX509cert;
      }

      PrivateKey spPrivateKey = this.loadPrivateKeyFromProp("saml.sp.privatekey");
      if (spPrivateKey != null) {
         this.spPrivateKey = spPrivateKey;
      }

      Boolean authnRequestsSigned = this.loadBooleanProperty("saml.security.authnrequest_signed");
      if (authnRequestsSigned != null) {
         this.authnRequestsSigned = authnRequestsSigned;
      }
   }

   private X509Certificate loadCertificateFromProp(String propertyKey) {
      String certString = this.prop.getProperty(propertyKey);
      if (certString != null && !certString.isEmpty()) {
         try {
            return SamlUtil.loadCert(certString);
         } catch (CertificateException var4) {
            LOGGER.log(Level.SEVERE, "Error loading certificate from properties.", (Throwable)var4);
            return null;
         }
      } else {
         return null;
      }
   }

   private PrivateKey loadPrivateKeyFromProp(String propertyKey) {
      String keyString = this.prop.getProperty(propertyKey);
      if (keyString != null && !keyString.isEmpty()) {
         try {
            return SamlUtil.loadPrivateKey(keyString);
         } catch (Exception var4) {
            LOGGER.log(Level.SEVERE, "Error loading privatekey from properties.", (Throwable)var4);
            return null;
         }
      } else {
         return null;
      }
   }

   private URL loadURLProperty(String propertyKey) {
      String urlPropValue = this.prop.getProperty(propertyKey);
      if (urlPropValue != null && !urlPropValue.isEmpty()) {
         try {
            return new URL(urlPropValue.trim());
         } catch (MalformedURLException var4) {
            LOGGER.log(Level.SEVERE, "'" + propertyKey + "' contains malformed url.", (Throwable)var4);
            return null;
         }
      } else {
         return null;
      }
   }

   private String loadStringProperty(String propertyKey) {
      String propValue = this.prop.getProperty(propertyKey);
      if (propValue != null) {
         propValue = propValue.trim();
      }

      return propValue;
   }

   public String getIdpAuthnRequestBinding() {
      return this.idpAuthnRequestBinding;
   }

   public String getIdpSingleLogoutServiceBinding() {
      return this.idpSingleLogoutServiceBinding;
   }
}
