package com.manageengine.idmf.fw.iamapps.server.saml;

import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.iamapps.server.IDMAppAttribute;
import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.security.PrivateKey;
import java.security.cert.CertificateExpiredException;
import java.security.cert.X509Certificate;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.joda.time.DateTime;
import org.json.JSONArray;
import org.json.JSONObject;
import org.opensaml.Configuration;
import org.opensaml.DefaultBootstrap;
import org.opensaml.common.SAMLVersion;
import org.opensaml.common.impl.SecureRandomIdentifierGenerator;
import org.opensaml.saml2.core.Assertion;
import org.opensaml.saml2.core.Attribute;
import org.opensaml.saml2.core.AttributeStatement;
import org.opensaml.saml2.core.AttributeValue;
import org.opensaml.saml2.core.Audience;
import org.opensaml.saml2.core.AudienceRestriction;
import org.opensaml.saml2.core.AuthnContext;
import org.opensaml.saml2.core.AuthnContextClassRef;
import org.opensaml.saml2.core.AuthnStatement;
import org.opensaml.saml2.core.Conditions;
import org.opensaml.saml2.core.Issuer;
import org.opensaml.saml2.core.NameID;
import org.opensaml.saml2.core.Response;
import org.opensaml.saml2.core.Status;
import org.opensaml.saml2.core.StatusCode;
import org.opensaml.saml2.core.StatusMessage;
import org.opensaml.saml2.core.Subject;
import org.opensaml.saml2.core.SubjectConfirmation;
import org.opensaml.saml2.core.SubjectConfirmationData;
import org.opensaml.saml2.core.impl.AssertionBuilder;
import org.opensaml.saml2.core.impl.AttributeBuilder;
import org.opensaml.saml2.core.impl.AttributeStatementBuilder;
import org.opensaml.saml2.core.impl.AudienceBuilder;
import org.opensaml.saml2.core.impl.AudienceRestrictionBuilder;
import org.opensaml.saml2.core.impl.AuthnContextBuilder;
import org.opensaml.saml2.core.impl.AuthnContextClassRefBuilder;
import org.opensaml.saml2.core.impl.AuthnStatementBuilder;
import org.opensaml.saml2.core.impl.ConditionsBuilder;
import org.opensaml.saml2.core.impl.IssuerBuilder;
import org.opensaml.saml2.core.impl.NameIDBuilder;
import org.opensaml.saml2.core.impl.ResponseBuilder;
import org.opensaml.saml2.core.impl.StatusBuilder;
import org.opensaml.saml2.core.impl.StatusCodeBuilder;
import org.opensaml.saml2.core.impl.StatusMessageBuilder;
import org.opensaml.saml2.core.impl.SubjectBuilder;
import org.opensaml.saml2.core.impl.SubjectConfirmationBuilder;
import org.opensaml.saml2.core.impl.SubjectConfirmationDataBuilder;
import org.opensaml.xml.io.Marshaller;
import org.opensaml.xml.io.MarshallerFactory;
import org.opensaml.xml.schema.XSString;
import org.opensaml.xml.schema.impl.XSStringBuilder;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class SSOSAMLResponseBuilder extends SSOSAMLConstants {
   private static final Logger LOGGER = Logger.getLogger("IDMLogger");

   public static String getSAMLResponse(JSONObject samlProps) throws CertificateExpiredException, Exception {
      try {
         DefaultBootstrap.bootstrap();
         String emailId = samlProps.optString("EMAIL_ID", null);
         String responseIssuer = samlProps.optString("SAML_RESPONSE_ISSUER", null);
         String serviceurl = null;
         String assertionURL = null;
         if (samlProps.has("AssertionConsumerServiceURL")) {
            serviceurl = samlProps.optString("AssertionConsumerServiceURL", null);
         }

         if (samlProps.has("Audience")) {
            assertionURL = samlProps.optString("Audience", null);
            if (serviceurl == null) {
               serviceurl = assertionURL;
               samlProps.put("AssertionConsumerServiceURL", assertionURL);
            }
         } else if (serviceurl != null) {
            assertionURL = serviceurl;
         }

         SecureRandomIdentifierGenerator generator = new SecureRandomIdentifierGenerator();
         String responseId = generator.generateIdentifier().trim();
         String assertionId = generator.generateIdentifier().trim();
         JSONObject samlResponseParams = new JSONObject();
         samlResponseParams.put("_ASSERTION_ID", assertionId);
         samlResponseParams.put("_SAML_RESPONSE_SESSION_NOTONORAFTER", samlProps.opt("SAML_RESPONSE_SESSION_NOTONORAFTER"));
         if (samlProps.has("ID")) {
            samlResponseParams.put("_REQUEST_ID", samlProps.optString("ID", null));
         }

         samlResponseParams.put("_RESPONSE_ID", responseId);
         samlResponseParams.put("_ISSUER", responseIssuer);
         samlResponseParams.put("_NAMEID", emailId);
         if (serviceurl != null) {
            samlResponseParams.put("_ACS_URL", serviceurl);
         }

         samlResponseParams.put("_ASSRTION_URL", assertionURL);
         if (samlProps.has("USER_ATTRIB_DETAILS")) {
            samlResponseParams.put("USER_ATTRIB_DETAILS", samlProps.getJSONArray("USER_ATTRIB_DETAILS"));
         }

         samlResponseParams.putOpt("NAMEID_FORMAT", samlProps.opt("NAMEID_FORMAT"));
         String samlResponse = buildSAMLResponse(samlResponseParams);
         samlResponse = getSignedSAMLResponse(
            samlResponse,
            SSOSAMLUtil.getPrivateKey(samlProps.optString("PRIVATE_KEY", null)),
            samlProps.optString("SHA_METHOD", null),
            samlProps.getBoolean("SIGNED_SAML_RESPONSE"),
            samlProps.optString("CN_METHOD", null),
            samlProps.optString("CERTIFICATE", null)
         );
         LOGGER.log(Level.FINE, samlResponse);
         return SSOSAMLUtil.base64Encode(samlResponse);
      } catch (CertificateExpiredException var10) {
         throw new CertificateExpiredException("Expired X-509 Certificate");
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred while setting SAML response :: " + var11.getMessage(), (Throwable)var11);
         return null;
      }
   }

   public static String buildSAMLResponse(JSONObject samlResponseParams) throws Exception {
      try {
         Response samlResponse = new ResponseBuilder().buildObject();
         Issuer issuer = buildIssuer(samlResponseParams.optString("_ISSUER", null));
         samlResponse.setIssuer(issuer);
         samlResponse.setID(samlResponseParams.optString("_RESPONSE_ID", null));
         if (samlResponseParams.has("_REQUEST_ID")) {
            samlResponse.setInResponseTo(samlResponseParams.optString("_REQUEST_ID", null));
         }

         samlResponse.setDestination(samlResponseParams.optString("_ACS_URL", null));
         samlResponse.setStatus(buildStatus("urn:oasis:names:tc:SAML:2.0:status:Success", null));
         samlResponse.setVersion(SAMLVersion.VERSION_20);
         DateTime issueInstant = new DateTime();
         samlResponse.setIssueInstant(issueInstant);
         Assertion assertion = buildSAMLAssertion(samlResponseParams, issueInstant);
         samlResponse.getAssertions().add(assertion);
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         DocumentBuilder builder = factory.newDocumentBuilder();
         Document document = builder.newDocument();
         MarshallerFactory fact = Configuration.getMarshallerFactory();
         Marshaller marshaller = fact.getMarshaller(samlResponse);
         marshaller.marshall(samlResponse, document);
         Transformer transformer = TransformerFactory.newInstance().newTransformer();
         StringWriter stringWriter = new StringWriter();
         StreamResult streamResult = new StreamResult(stringWriter);
         DOMSource source = new DOMSource(document);
         transformer.transform(source, streamResult);
         stringWriter.close();
         String samlResponseXML = stringWriter.toString();
         LOGGER.log(Level.INFO, samlResponseXML);
         return samlResponseXML;
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, null, var15);
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var15);
         return null;
      }
   }

   private static Assertion buildSAMLAssertion(JSONObject samlResponseParams, DateTime issueInstant) throws Exception {
      try {
         Assertion samlAssertion = new AssertionBuilder().buildObject();
         samlAssertion.setID(samlResponseParams.optString("_ASSERTION_ID", null));
         samlAssertion.setVersion(SAMLVersion.VERSION_20);
         samlAssertion.setIssueInstant(issueInstant);
         int timeToExpire = 2;
         String responseExpireTime = samlResponseParams.optString("SAML_RESPONSE_NOTONORAFTER", CommonUtil.getProductParamValue("SAML_RESPONSE_NOTONORAFTER"));
         if (responseExpireTime != null && !responseExpireTime.equals("")) {
            timeToExpire = Integer.parseInt(responseExpireTime);
         }

         DateTime notOnOrAfter = new DateTime(issueInstant.getMillis() + timeToExpire * 60 * 60 * 1000);
         Issuer issuer = buildIssuer(samlResponseParams.optString("_ISSUER", null));
         samlAssertion.setIssuer(issuer);
         Subject subject = new SubjectBuilder().buildObject();
         NameID nameId = new NameIDBuilder().buildObject();
         nameId.setValue(samlResponseParams.optString("_NAMEID", null));
         nameId.setFormat(samlResponseParams.optString("NAMEID_FORMAT", "urn:oasis:names:tc:SAML:1.1:nameid-format:emailAddress"));
         subject.setNameID(nameId);
         SubjectConfirmation subjectConfirmation = new SubjectConfirmationBuilder().buildObject();
         subjectConfirmation.setMethod("urn:oasis:names:tc:SAML:2.0:cm:bearer");
         SubjectConfirmationData subjectConfirmationData = new SubjectConfirmationDataBuilder().buildObject();
         subjectConfirmationData.setRecipient(samlResponseParams.optString("_ACS_URL", null));
         subjectConfirmationData.setNotOnOrAfter(notOnOrAfter);
         if (samlResponseParams.has("_REQUEST_ID")) {
            subjectConfirmationData.setInResponseTo(samlResponseParams.optString("_REQUEST_ID", null));
         }

         subjectConfirmation.setSubjectConfirmationData(subjectConfirmationData);
         subject.getSubjectConfirmations().add(subjectConfirmation);
         samlAssertion.setSubject(subject);
         AuthnStatement authStmt = new AuthnStatementBuilder().buildObject();
         authStmt.setAuthnInstant(new DateTime());
         authStmt.setSessionIndex(samlResponseParams.optString("_RESPONSE_ID", null));
         DateTime sessionNotOnAfter = notOnOrAfter;
         if (samlResponseParams.opt("_SAML_RESPONSE_SESSION_NOTONORAFTER") != null) {
            int sessionNotOnAfterVal = samlResponseParams.getInt("_SAML_RESPONSE_SESSION_NOTONORAFTER");
            sessionNotOnAfter = null;
            if (sessionNotOnAfterVal != -1) {
               sessionNotOnAfter = new DateTime(issueInstant.getMillis()).plusDays(sessionNotOnAfterVal);
            }
         }

         authStmt.setSessionNotOnOrAfter(sessionNotOnAfter);
         AuthnContext authContext = new AuthnContextBuilder().buildObject();
         AuthnContextClassRef authCtxClassRef = new AuthnContextClassRefBuilder().buildObject();
         authCtxClassRef.setAuthnContextClassRef("urn:oasis:names:tc:SAML:2.0:ac:classes:PasswordProtectedTransport");
         authContext.setAuthnContextClassRef(authCtxClassRef);
         authStmt.setAuthnContext(authContext);
         samlAssertion.getAuthnStatements().add(authStmt);
         if (samlResponseParams.has("USER_ATTRIB_DETAILS")) {
            samlAssertion.getAttributeStatements().add(buildAttributeStatement(samlResponseParams.getJSONArray("USER_ATTRIB_DETAILS")));
         }

         AudienceRestriction audienceRestriction = new AudienceRestrictionBuilder().buildObject();
         Audience audience = new AudienceBuilder().buildObject();
         audience.setAudienceURI(samlResponseParams.optString("_ASSRTION_URL", null));
         audienceRestriction.getAudiences().add(audience);
         Conditions conditions = new ConditionsBuilder().buildObject();
         DateTime notBeforeTime = new DateTime(issueInstant.getMillis()).minusMinutes(3);
         conditions.setNotBefore(notBeforeTime);
         conditions.setNotOnOrAfter(notOnOrAfter);
         conditions.getAudienceRestrictions().add(audienceRestriction);
         samlAssertion.setConditions(conditions);
         return samlAssertion;
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, null, var19);
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var19);
         return null;
      }
   }

   public static Issuer buildIssuer(String issuerURL) {
      try {
         IssuerBuilder issuerBuilder = new IssuerBuilder();
         Issuer issuer = issuerBuilder.buildObject();
         issuer.setValue(issuerURL);
         return issuer;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
         return null;
      }
   }

   private static Status buildStatus(String successStatus, String statusMsg) {
      Status status = new StatusBuilder().buildObject();
      StatusCode statusCode = new StatusCodeBuilder().buildObject();
      statusCode.setValue(successStatus);
      status.setStatusCode(statusCode);
      if (statusMsg != null) {
         StatusMessage statMesssage = new StatusMessageBuilder().buildObject();
         statMesssage.setMessage(statusMsg);
         status.setStatusMessage(statMesssage);
      }

      return status;
   }

   private static AttributeStatement buildAttributeStatement(JSONArray userAttributes) throws Exception {
      AttributeStatement attributeStmt = null;

      try {
         if (userAttributes != null) {
            attributeStmt = new AttributeStatementBuilder().buildObject();

            for (int i = 0; i < userAttributes.length(); i++) {
               Attribute attribute = new AttributeBuilder().buildObject();
               JSONObject userAttribute = userAttributes.getJSONObject(i);
               String attribName = userAttribute.optString("ATTRIB_NAME", null);
               Object attribValue = userAttribute.opt("ATTRIB_VALUE");
               attribute.setName(attribName);
               attribute.setNameFormat("urn:oasis:names:tc:SAML:2.0:attrname-format:unspecified");
               IDMAppAttribute attr = (IDMAppAttribute)attribValue;
               if (attr.isMultiValued()) {
                  JSONArray attrArr = (JSONArray)attr.getAttribValue();

                  for (int j = 0; j < attrArr.length(); j++) {
                     setSAMLAttributeValue(attribute, attrArr.getString(j));
                  }
               } else {
                  setSAMLAttributeValue(attribute, (String)attr.getAttribValue());
               }

               attributeStmt.getAttributes().add(attribute);
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var10);
      }

      return attributeStmt;
   }

   private static void setSAMLAttributeValue(Attribute attribute, String attributeValue) {
      XSStringBuilder stringBuilder = (XSStringBuilder)Configuration.getBuilderFactory().getBuilder(XSString.TYPE_NAME);
      XSString stringValue = (XSString)stringBuilder.buildObject(AttributeValue.DEFAULT_ELEMENT_NAME, XSString.TYPE_NAME);
      stringValue.setValue(attributeValue);
      attribute.getAttributeValues().add(stringValue);
   }

   public static String getSignedSAMLResponse(
      String samlResponse, PrivateKey privateKey, String shaMethod, boolean signedSAMLResponse, String cnMethod, String certificate
   ) throws CertificateExpiredException, Exception {
      try {
         Document documentResponse = SSOSAMLUtil.stringToXMLDocument(samlResponse);
         X509Certificate cert = SSOSAMLUtil.get509Cert(certificate);
         NodeList nodelist = documentResponse.getElementsByTagName("saml2:Assertion");
         Node nodeSamlAssertion = nodelist.item(0);
         String SHA = "http://www.w3.org/2000/09/xmldsig#sha1";
         String RSA_SHA = "http://www.w3.org/2000/09/xmldsig#rsa-sha1";
         if (shaMethod.equals("SHA256")) {
            SHA = "http://www.w3.org/2001/04/xmlenc#sha256";
            RSA_SHA = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256";
         }

         samlResponse = SSOSAMLUtil.addSign(nodeSamlAssertion, privateKey, cert, RSA_SHA, SHA, cnMethod);
         DocumentBuilder documentBuilder = CommonUtil.getSecurityDocumentBuilder();
         Element nodeSignedSamlAssertion = documentBuilder.parse(new ByteArrayInputStream(samlResponse.getBytes())).getDocumentElement();
         Node copiedNode = documentResponse.importNode(nodeSignedSamlAssertion, true);
         documentResponse.getDocumentElement().replaceChild(copiedNode, documentResponse.getElementsByTagName("saml2:Assertion").item(0));
         samlResponse = SSOSAMLUtil.convertDocumentToString(documentResponse);
         return !signedSAMLResponse ? samlResponse : getSignedSAMLMsg(samlResponse, privateKey, shaMethod, cnMethod, certificate);
      } catch (CertificateExpiredException var15) {
         throw new CertificateExpiredException("Expired X-509 Certificate");
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, null, var16);
         return null;
      }
   }

   public static String getSignedSAMLMsg(String samlResponse, PrivateKey privateKey, String shaMethod, String cnMethod, String certificate) throws Exception {
      try {
         Document document = SSOSAMLUtil.stringToXMLDocument(samlResponse);
         X509Certificate cert = SSOSAMLUtil.get509Cert(certificate);
         String SHA = "http://www.w3.org/2000/09/xmldsig#sha1";
         String RSA_SHA = "http://www.w3.org/2000/09/xmldsig#rsa-sha1";
         if (shaMethod.equals("SHA256")) {
            SHA = "http://www.w3.org/2001/04/xmlenc#sha256";
            RSA_SHA = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256";
         }

         return SSOSAMLUtil.addSign(document, privateKey, cert, RSA_SHA, SHA, cnMethod);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, null, var9);
         return null;
      }
   }
}
