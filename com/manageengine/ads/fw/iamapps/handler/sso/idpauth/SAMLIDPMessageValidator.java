package com.manageengine.ads.fw.iamapps.handler.sso.idpauth;

import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.iamapps.handler.sso.SSOSAMLConstants;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.StringReader;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.Date;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.xml.parsers.DocumentBuilder;
import org.joda.time.DateTime;
import org.joda.time.DateTimeZone;
import org.json.JSONObject;
import org.opensaml.DefaultBootstrap;
import org.opensaml.saml2.core.Assertion;
import org.opensaml.saml2.core.AuthnStatement;
import org.opensaml.saml2.core.Conditions;
import org.opensaml.saml2.core.EncryptedAssertion;
import org.opensaml.saml2.core.LogoutRequest;
import org.opensaml.saml2.core.LogoutResponse;
import org.opensaml.saml2.core.Response;
import org.opensaml.saml2.core.Status;
import org.opensaml.saml2.core.StatusCode;
import org.opensaml.saml2.core.Subject;
import org.opensaml.saml2.core.validator.AssertionSchemaValidator;
import org.opensaml.saml2.core.validator.AuthnStatementSchemaValidator;
import org.opensaml.saml2.core.validator.ConditionsSpecValidator;
import org.opensaml.saml2.core.validator.LogoutRequestSchemaValidator;
import org.opensaml.saml2.core.validator.LogoutResponseSchemaValidator;
import org.opensaml.saml2.core.validator.ResponseSchemaValidator;
import org.opensaml.saml2.core.validator.StatusSchemaValidator;
import org.opensaml.saml2.core.validator.SubjectSchemaValidator;
import org.opensaml.saml2.encryption.Decrypter;
import org.opensaml.saml2.encryption.EncryptedElementTypeEncryptedKeyResolver;
import org.opensaml.xml.Configuration;
import org.opensaml.xml.encryption.ChainingEncryptedKeyResolver;
import org.opensaml.xml.encryption.InlineEncryptedKeyResolver;
import org.opensaml.xml.encryption.SimpleRetrievalMethodEncryptedKeyResolver;
import org.opensaml.xml.security.keyinfo.StaticKeyInfoCredentialResolver;
import org.opensaml.xml.security.x509.BasicX509Credential;
import org.opensaml.xml.signature.SignableXMLObject;
import org.opensaml.xml.signature.Signature;
import org.opensaml.xml.signature.SignatureValidator;
import org.opensaml.xml.validation.ValidationException;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

public class SAMLIDPMessageValidator {
   private static final Logger LOGGER = Logger.getLogger("ADSLogger");

   public static Assertion decryptAssertion(EncryptedAssertion encryptedAssertion, JSONObject samlConfigDetails) throws Exception {
      Assertion decryptedAssertion = null;

      try {
         PrivateKey privateKey = null;
         String privateKeyStr = null;
         if (samlConfigDetails.optString("ENCRYPTION_CERT_SELECTED").equalsIgnoreCase("CA_SIGNED")) {
            privateKeyStr = samlConfigDetails.getString("CA_SIGNED_PRIVATE_KEY");
         } else {
            privateKeyStr = SAMLIDPUtil.getSelfSignedKeyFromFile(SSOSAMLConstants.SP_SAML_ENC_PRIV_PEM);
         }

         privateKey = SAMLIDPUtil.getPrivateKey(privateKeyStr);
         BasicX509Credential decryptionCredential = new BasicX509Credential();
         decryptionCredential.setPrivateKey(privateKey);
         StaticKeyInfoCredentialResolver resolver = new StaticKeyInfoCredentialResolver(decryptionCredential);
         ChainingEncryptedKeyResolver keyResolver = new ChainingEncryptedKeyResolver();
         keyResolver.getResolverChain().add(new InlineEncryptedKeyResolver());
         keyResolver.getResolverChain().add(new EncryptedElementTypeEncryptedKeyResolver());
         keyResolver.getResolverChain().add(new SimpleRetrievalMethodEncryptedKeyResolver());
         Decrypter decrypter = new Decrypter(null, resolver, keyResolver);
         decrypter.setRootInNewDocument(true);
         return decrypter.decrypt(encryptedAssertion);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception while decrypting the SAML Assertion :: " + var9.getMessage());
         throw new Exception("ads.login.common.error.saml_assertion_decryption_failed");
      }
   }

   public static void validateSignature(SignableXMLObject samlObject, JSONObject samlConfigDetails) throws SecurityException {
      BasicX509Credential credential = new BasicX509Credential();

      try {
         String pubKey = samlConfigDetails.optString("PUBLIC_KEY", null);
         if (!pubKey.contains("-----BEGIN CERTIFICATE-----")) {
            pubKey = "-----BEGIN CERTIFICATE-----\n" + pubKey + "-----END CERTIFICATE-----";
         } else {
            pubKey = pubKey.replaceAll("-----BEGIN CERTIFICATE-----", "-----BEGIN CERTIFICATE-----\n");
         }

         byte[] certByte = pubKey.getBytes();
         CertificateFactory certificateFactory = CertificateFactory.getInstance("X.509");
         InputStream certInputStream = new ByteArrayInputStream(certByte);
         Certificate certificate = certificateFactory.generateCertificate(certInputStream);
         PublicKey publicKey = SAMLIDPUtil.getPublicKey(certificate.getPublicKey().getEncoded());
         credential.setPublicKey(publicKey);
         Signature signature = samlObject.getSignature();
         String sigAlg = signature.getSignatureAlgorithm();
         String configuredSigAlgo = samlConfigDetails.optString("ASSERTION_SIG_ALG");
         if (configuredSigAlgo.length() > 0) {
            String signatureAlgorithm = SAMLIDPUtil.getSigAlgStr(configuredSigAlgo);
            if (!sigAlg.equals(signatureAlgorithm)) {
               throw new Exception("ads.login.common.error.invalid_saml_signature_algorithm");
            }
         } else {
            LOGGER.log(Level.INFO, "Configured signature algorithm not found");
         }

         SignatureValidator signatureValidator = new SignatureValidator(credential);
         signatureValidator.validate(samlObject.getSignature());
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var13.getMessage());
         throw new SecurityException("SAML Signature could not be validated");
      }
   }

   public static Object getXMLObject(String samlXMLStr) {
      try {
         String samlResponseStr = SAMLIDPUtil.decode(samlXMLStr);
         InputSource inputSource = new InputSource(new StringReader(samlResponseStr));
         DocumentBuilder builder = CommonUtil.getSecurityDocumentBuilder();
         Element element = builder.parse(inputSource).getDocumentElement();
         return Configuration.getUnmarshallerFactory().getUnmarshaller(element).unmarshall(element);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Unable to process SAML request", (Throwable)var5);
         return null;
      }
   }

   public static JSONObject validateSAMLResponse(HttpServletRequest request) throws Exception {
      Response samlResponse = null;
      Assertion assertion = null;
      Subject samlSubject = null;
      Status status = null;
      StatusCode statusCode = null;
      JSONObject userDetails = null;
      String samlNameID = null;
      String samlNameIDFormat = null;
      String responseIssuerUrl = null;
      String urlConfigId = (String)request.getAttribute("URL_CONFIG_ID");
      Long authConfigId = 0L;
      JSONObject samlConfigDetails = null;

      try {
         DefaultBootstrap.bootstrap();
         samlResponse = (Response)getXMLObject(request.getParameter("SAMLResponse"));

         try {
            new ResponseSchemaValidator().validate(samlResponse);
            responseIssuerUrl = samlResponse.getIssuer().getValue();
            if (!SAMLIDPAuthHandler.isValidIssuerUrl(responseIssuerUrl, urlConfigId)) {
               throw new Exception("ads.login.common.error.invalid_issuer_url_found");
            }

            samlConfigDetails = SAMLIDPAuthHandler.getSAMLConfigDetails(urlConfigId);
            authConfigId = samlConfigDetails.getLong("AUTH_CONFIG_ID");
            status = samlResponse.getStatus();
            new StatusSchemaValidator().validate(status);
            statusCode = status.getStatusCode();
            String statusMessage = statusCode.getValue();
            if (!"urn:oasis:names:tc:SAML:2.0:status:Success".equals(statusMessage)) {
               throw new Exception("ads.login.common.error.saml_response_status_not_success");
            }

            if (samlConfigDetails.optBoolean("SAML_ASSERTION_ENCRYPTED", false)) {
               if (samlResponse.getEncryptedAssertions().size() <= 0) {
                  throw new Exception("ads.login.common.error.no_encrypted_assertion_found");
               }

               for (EncryptedAssertion encryptedAssertion : samlResponse.getEncryptedAssertions()) {
                  assertion = decryptAssertion(encryptedAssertion, samlConfigDetails);
               }
            } else {
               if (samlResponse.getAssertions().size() <= 0) {
                  throw new Exception("ads.login.common.error.no_assertion_found");
               }

               if (samlResponse.getAssertions().size() > 1) {
                  throw new Exception("ads.login.common.error.invalid_assertion_count");
               }

               assertion = (Assertion)samlResponse.getAssertions().get(0);
            }

            new AssertionSchemaValidator().validate(assertion);
         } catch (ValidationException var49) {
            LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var49.getMessage());
            throw new Exception("ads.login.common.error.invalid_saml_response_or_assertion");
         }

         String assertionIssuerUrl = assertion.getIssuer().getValue();
         String requestID = (String)request.getSession().getAttribute(assertionIssuerUrl);
         String inResponseTo = samlResponse.getInResponseTo();
         String authFlow = (String)request.getAttribute("AUTH_FLOW");
         String relayState = request.getParameter("RelayState") != null ? request.getParameter("RelayState") : "";
         if (!"".equals(relayState)) {
            relayState = SAMLIDPUtil.decode(relayState);
         }

         if (authFlow.equals("FACTOR_AUTHENTICATION")) {
            if (inResponseTo == null) {
               throw new Exception("ads.login.common.error.idp_initiated_saml");
            }

            if (!SAMLIDPAuthHandler.isInResponseToValid(inResponseTo)) {
               throw new Exception("ads.login.common.error.invalid_saml_invalid_inresponseto");
            }
         }

         String samlFlow = "IDP_INITIATED_SAML_SSO";
         if (authFlow.equals("SAML_LOGIN") && inResponseTo != null) {
            samlFlow = "SP_INITIATED_SAML_SSO";
         }

         request.getSession().setAttribute("SAML_FLOW", samlFlow);
         request.setAttribute("REQUEST_ID", inResponseTo);
         String authMode = "SAML_LOGIN".equals(authFlow) ? "LOGIN_AUTH" : relayState.substring(relayState.lastIndexOf("/") + 1, relayState.length());
         long reqAuthBit = SAMLIDPAuthHandler.getAuthModeBitVsName(authMode);
         long assignedAuthBit = samlConfigDetails.getLong("AUTH_MODE_BIT");
         boolean isSAMLResSignForced = samlConfigDetails.has("SAML_RESPONSE_SIGNED")
            ? Boolean.parseBoolean(samlConfigDetails.getString("SAML_RESPONSE_SIGNED"))
            : false;
         boolean isAssertionSignForced = samlConfigDetails.has("SAML_ASSERTION_SIGNED")
            ? Boolean.parseBoolean(samlConfigDetails.getString("SAML_ASSERTION_SIGNED"))
            : false;
         boolean isSAMLResponseSigned = false;
         boolean isSAMLAssertionSigned = false;
         if ((reqAuthBit & assignedAuthBit) != reqAuthBit) {
            throw new Exception("ads.login.common.error.invalid_saml_config_id_found");
         }

         if (samlConfigDetails.length() > 0) {
            try {
               if (samlResponse.isSigned()) {
                  validateSignature(samlResponse, samlConfigDetails);
                  isSAMLResponseSigned = true;
               } else if (isSAMLResSignForced) {
                  throw new Exception("ads.login.common.error.no_signature_found_response");
               }

               if (assertion.isSigned()) {
                  validateSignature(assertion, samlConfigDetails);
                  isSAMLAssertionSigned = true;
               } else if (isAssertionSignForced) {
                  throw new Exception("ads.login.common.error.no_signature_found_assertion");
               }

               if (!isSAMLResponseSigned && !isSAMLAssertionSigned) {
                  throw new Exception("ads.login.common.error.no_signature_found_assertion");
               }
            } catch (SecurityException var48) {
               throw new Exception("ads.login.common.error.invalid_saml_signature");
            }

            try {
               Conditions samlConditions = assertion.getConditions();
               DateTime notBefore = samlConditions.getNotBefore();
               DateTime notOnOrAfter = samlConditions.getNotOnOrAfter();
               TimeZone tz = TimeZone.getDefault();
               new Date(new Date().getTime() - tz.getRawOffset());
               DateTime sysDateTime = new DateTime(DateTimeZone.UTC);
               String seconds = SAMLIDPAuthHandler.getAuthConfigParamValue("SAML_ADDITIONAL_SECONDS_TO_SERVER_TIME", authConfigId);
               if (seconds != null) {
                  sysDateTime = sysDateTime.plusSeconds(Integer.parseInt(seconds));
               }

               if (!notBefore.isBefore(sysDateTime)) {
                  throw new Exception("ads.login.common.error.incorrect_saml_assertion_notbefore");
               }

               if (!notOnOrAfter.isAfter(sysDateTime)) {
                  throw new Exception("ads.login.common.error.incorrect_saml_assertion_notonorafter");
               }

               new ConditionsSpecValidator().validate(samlConditions);
               samlSubject = assertion.getSubject();
               new SubjectSchemaValidator().validate(samlSubject);
               AuthnStatement authnStatement = (AuthnStatement)assertion.getAuthnStatements().get(0);
               new AuthnStatementSchemaValidator().validate(authnStatement);
            } catch (ValidationException var46) {
               LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var46.getMessage());
               throw new Exception("ads.login.common.error.incorret_invalid_saml_subject");
            }
         }
      } catch (Exception var50) {
         LOGGER.log(Level.SEVERE, "EXCEPTION while validating SAML Response " + I18N.getInstance().getBundle().getString(var50.getMessage()), (Throwable)var50);
         request.setAttribute("statusMessage", var50.getMessage());
      } finally {
         try {
            samlNameID = samlSubject.getNameID().getValue();
            samlNameIDFormat = samlSubject.getNameID().getFormat();
            if (!"".equals(samlNameID)) {
               userDetails = new JSONObject();
               userDetails.put("userName", samlNameID);
               userDetails.put("SAML_SUBJECT", samlNameID);
               userDetails.put("SAML_NAMEID_FORMAT", samlNameIDFormat);
               userDetails.put("SAML_SESSION_INDEX", ((AuthnStatement)assertion.getAuthnStatements().get(0)).getSessionIndex());
            }
         } catch (Exception var47) {
            LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var47.getMessage());
            throw new Exception("ads.login.common.error.saml_subject_nameid_not_found");
         }
      }

      return userDetails;
   }

   public static boolean isValidSAMLLogoutRequest(HttpServletRequest request) throws Exception {
      LogoutRequest logoutRequest = null;
      String urlConfigId = (String)request.getAttribute("URL_CONFIG_ID");

      try {
         if (!SAMLIDPAuthHandler.isValidUrlConfigId(urlConfigId)) {
            return false;
         }

         DefaultBootstrap.bootstrap();
         logoutRequest = (LogoutRequest)getXMLObject(request.getParameter("SAMLRequest"));

         try {
            new LogoutRequestSchemaValidator().validate(logoutRequest);
         } catch (ValidationException var11) {
            LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var11.getMessage(), (Throwable)var11);
            throw new Exception("ads.login.common.error.unable_to_validate_saml_logout_request");
         }

         JSONObject samlConfig = SAMLIDPAuthHandler.getSAMLConfigDetails(urlConfigId);
         String reqId = logoutRequest.getID();
         request.setAttribute("SAML_LOGOUT_REQUEST_ID", reqId);
         long reqModeBit = SAMLIDPAuthHandler.getAuthModeBitVsName("LOGIN_AUTH");
         long assignedAuthBit = samlConfig.getLong("AUTH_MODE_BIT");
         if ((reqModeBit & assignedAuthBit) != reqModeBit) {
            throw new Exception("ads.login.common.error.invalid_saml_config_id_found");
         }

         try {
            if (logoutRequest.isSigned()) {
               validateSignature(logoutRequest, samlConfig);
            }
         } catch (SecurityException var12) {
            throw new Exception("ads.login.common.error.invalid_saml_signature");
         }

         String samlSubjectSess = (String)request.getSession().getAttribute("SAML_SUBJECT");
         String samlSubject = logoutRequest.getNameID().getValue();
         if (samlSubjectSess != null && samlSubject != null && samlSubject.equals(samlSubjectSess)) {
            return true;
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var13.getMessage(), (Throwable)var13);
         request.setAttribute("statusMessage", var13.getMessage());
      }

      return false;
   }

   public static boolean isValidSAMLLogoutResponse(HttpServletRequest request) throws Exception {
      LogoutResponse logoutResponse = null;
      Status status = null;
      StatusCode statusCode = null;
      String urlConfigId = (String)request.getAttribute("URL_CONFIG_ID");

      try {
         DefaultBootstrap.bootstrap();
         logoutResponse = (LogoutResponse)getXMLObject(request.getParameter("SAMLResponse"));
         String reqId = logoutResponse.getInResponseTo();
         SAMLIDPAuthHandler.deleteSAMLLogoutRequestId(reqId);

         try {
            new LogoutResponseSchemaValidator().validate(logoutResponse);
            status = logoutResponse.getStatus();
            new StatusSchemaValidator().validate(status);
            statusCode = status.getStatusCode();
            String statusMessage = statusCode.getValue();
            if (!"urn:oasis:names:tc:SAML:2.0:status:Success".equals(statusMessage)) {
               throw new Exception("ads.login.common.error.saml_response_status_not_success");
            }
         } catch (ValidationException var13) {
            LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var13.getMessage(), (Throwable)var13);
            throw new Exception("ads.login.common.error.unable_to_validate_saml_logout_response");
         }

         JSONObject samlConfig = SAMLIDPAuthHandler.getSAMLConfigDetails(urlConfigId);
         long reqModeBit = SAMLIDPAuthHandler.getAuthModeBitVsName("LOGIN_AUTH");
         long assignedAuthBit = samlConfig.getLong("AUTH_MODE_BIT");
         if ((reqModeBit & assignedAuthBit) != reqModeBit) {
            throw new Exception("ads.login.common.error.invalid_saml_config_id_found");
         } else {
            try {
               if (logoutResponse.isSigned()) {
                  validateSignature(logoutResponse, samlConfig);
               }
            } catch (SecurityException var12) {
               throw new Exception("ads.login.common.error.invalid_saml_signature");
            }

            return true;
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var14.getMessage(), (Throwable)var14);
         request.setAttribute("statusMessage", var14.getMessage());
         return false;
      }
   }
}
