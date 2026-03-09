package com.manageengine.ads.fw.iamapps.handler.sso.idpauth;

import com.manageengine.ads.fw.common.util.FileUtil;
import com.manageengine.ads.fw.iamapps.handler.sso.SSOSAMLConstants;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.StringWriter;
import java.net.URLEncoder;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.CertificateExpiredException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import javax.xml.crypto.dsig.CanonicalizationMethod;
import javax.xml.crypto.dsig.Reference;
import javax.xml.crypto.dsig.SignatureMethod;
import javax.xml.crypto.dsig.SignedInfo;
import javax.xml.crypto.dsig.Transform;
import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMSignContext;
import javax.xml.crypto.dsig.keyinfo.KeyInfoFactory;
import javax.xml.crypto.dsig.spec.C14NMethodParameterSpec;
import javax.xml.crypto.dsig.spec.TransformParameterSpec;
import javax.xml.parsers.DocumentBuilderFactory;
import org.apache.commons.lang3.EnumUtils;
import org.jdom.Document;
import org.jdom.input.DOMBuilder;
import org.jdom.input.SAXBuilder;
import org.jdom.output.XMLOutputter;
import org.joda.time.DateTime;
import org.json.JSONObject;
import org.opensaml.Configuration;
import org.opensaml.DefaultBootstrap;
import org.opensaml.common.SAMLVersion;
import org.opensaml.common.SignableSAMLObject;
import org.opensaml.common.impl.RandomIdentifierGenerator;
import org.opensaml.saml2.core.AuthnContextClassRef;
import org.opensaml.saml2.core.AuthnContextComparisonTypeEnumeration;
import org.opensaml.saml2.core.AuthnRequest;
import org.opensaml.saml2.core.Issuer;
import org.opensaml.saml2.core.LogoutRequest;
import org.opensaml.saml2.core.LogoutResponse;
import org.opensaml.saml2.core.NameID;
import org.opensaml.saml2.core.NameIDPolicy;
import org.opensaml.saml2.core.RequestedAuthnContext;
import org.opensaml.saml2.core.SessionIndex;
import org.opensaml.saml2.core.Status;
import org.opensaml.saml2.core.StatusCode;
import org.opensaml.saml2.core.StatusMessage;
import org.opensaml.saml2.core.impl.AuthnContextClassRefBuilder;
import org.opensaml.saml2.core.impl.AuthnRequestBuilder;
import org.opensaml.saml2.core.impl.IssuerBuilder;
import org.opensaml.saml2.core.impl.LogoutRequestBuilder;
import org.opensaml.saml2.core.impl.LogoutResponseBuilder;
import org.opensaml.saml2.core.impl.NameIDBuilder;
import org.opensaml.saml2.core.impl.NameIDPolicyBuilder;
import org.opensaml.saml2.core.impl.RequestedAuthnContextBuilder;
import org.opensaml.saml2.core.impl.SessionIndexBuilder;
import org.opensaml.saml2.core.impl.StatusBuilder;
import org.opensaml.saml2.core.impl.StatusCodeBuilder;
import org.opensaml.saml2.core.impl.StatusMessageBuilder;
import org.opensaml.saml2.metadata.AssertionConsumerService;
import org.opensaml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml2.metadata.KeyDescriptor;
import org.opensaml.saml2.metadata.NameIDFormat;
import org.opensaml.saml2.metadata.SPSSODescriptor;
import org.opensaml.saml2.metadata.SingleLogoutService;
import org.opensaml.saml2.metadata.impl.AssertionConsumerServiceBuilder;
import org.opensaml.saml2.metadata.impl.EntityDescriptorBuilder;
import org.opensaml.saml2.metadata.impl.KeyDescriptorBuilder;
import org.opensaml.saml2.metadata.impl.NameIDFormatBuilder;
import org.opensaml.saml2.metadata.impl.SPSSODescriptorBuilder;
import org.opensaml.saml2.metadata.impl.SingleLogoutServiceBuilder;
import org.opensaml.xml.XMLObjectBuilderFactory;
import org.opensaml.xml.io.Marshaller;
import org.opensaml.xml.security.credential.UsageType;
import org.opensaml.xml.signature.KeyInfo;
import org.opensaml.xml.signature.X509Data;
import org.opensaml.xml.signature.impl.KeyInfoBuilder;
import org.opensaml.xml.signature.impl.X509CertificateBuilder;
import org.opensaml.xml.signature.impl.X509DataBuilder;
import org.opensaml.xml.util.Base64;
import org.opensaml.xml.util.XMLHelper;
import org.w3c.dom.Attr;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class SAMLAuthnRequestBuilder {
   private static final Logger LOGGER = Logger.getLogger("ADSLogger");
   private XMLObjectBuilderFactory builderFactory = Configuration.getBuilderFactory();
   private static final String SAML2_ASSERTION = "urn:oasis:names:tc:SAML:2.0:assertion";

   public static void generateSAMLRequest(JSONObject samlConfiguration) {
      String samlRequest = "";
      String relayState = "";
      String sigAlg = "";

      try {
         AuthnRequest authnRequest = generateAuthnRequest(samlConfiguration);
         samlConfiguration.put("IDP_SAML_REQUEST_ID", authnRequest.getID());
         Marshaller marshaller = Configuration.getMarshallerFactory().getMarshaller(authnRequest);
         Element authDOM = marshaller.marshall(authnRequest);
         StringWriter rspWrt = new StringWriter();
         XMLHelper.writeNode(authDOM, rspWrt);
         String messageXML = rspWrt.toString();
         messageXML = messageXML.replaceAll("\n", "");
         LOGGER.log(Level.INFO, messageXML);
         Deflater deflater = new Deflater(8, true);
         ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
         DeflaterOutputStream deflaterOutputStream = new DeflaterOutputStream(byteArrayOutputStream, deflater);
         deflaterOutputStream.write(messageXML.getBytes());
         deflaterOutputStream.close();
         samlRequest = Base64.encodeBytes(byteArrayOutputStream.toByteArray(), 8);
         LOGGER.log(Level.INFO, samlRequest);
         samlRequest = URLEncoder.encode(samlRequest, "UTF-8");
         relayState = URLEncoder.encode(samlConfiguration.getString("RELAY_STATE"), "UTF-8");
         sigAlg = URLEncoder.encode("http://www.w3.org/2001/04/xmldsig-more#rsa-sha256", "UTF-8");
         samlConfiguration.put("IDP_SAML_LOGIN_REQUEST", samlRequest);
         samlConfiguration.put("RELAY_STATE", relayState);
         if (samlConfiguration.optString("SAML_REQ_BINDING", "GET").equals("GET") && samlConfiguration.optBoolean("SAML_REQUEST_SIGNED", false)) {
            String queryStr = "SAMLRequest=" + samlRequest + "&" + "RelayState" + "=" + relayState + "&" + "SigAlg" + "=" + sigAlg;
            String signatureForGetBinding = getSignatureForGetBinding(queryStr);
            samlConfiguration.put("SIGNATURE_VALUE", URLEncoder.encode(signatureForGetBinding, "UTF-8"));
            samlConfiguration.put("SIGNATURE_ALG", sigAlg);
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, null, var14);
      }
   }

   public static AuthnRequest generateAuthnRequest(JSONObject samlConfiguration) throws Exception {
      try {
         try {
            DefaultBootstrap.bootstrap();
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var6.getMessage(), (Throwable)var6);
         }

         DateTime issueInstant = new DateTime();
         RandomIdentifierGenerator random = new RandomIdentifierGenerator();
         AuthnRequest authnRequest = (AuthnRequest)new AuthnRequestBuilder().buildObject(AuthnRequest.DEFAULT_ELEMENT_NAME);
         String requestID = random.generateIdentifier();
         authnRequest.setID(requestID);
         authnRequest.setVersion(SAMLVersion.VERSION_20);
         if (samlConfiguration.optBoolean("WANT_ADDITONAL_AUTHN_PROPS", false)) {
            authnRequest.setProviderName(CommonUtil.getProductName());
            authnRequest.setProtocolBinding("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST");
         }

         authnRequest.setAssertionConsumerServiceURL(samlConfiguration.optString("ACS_URL", null));
         authnRequest.setIssueInstant(issueInstant);
         authnRequest.setDestination(samlConfiguration.optString("LOGIN_URL", null));
         authnRequest.setIssuer(generateIssuer(samlConfiguration.optString("SP_ISSUER_URL", null)));
         authnRequest.setNameIDPolicy(generateNameIDPolicy());
         String isAuthContextRequired = CommonUtil.getProductParamValue("SAML_AUTHN_CONTEXT_REQUIRED", "true");
         if (Boolean.valueOf(isAuthContextRequired)) {
            authnRequest.setRequestedAuthnContext(generateRequestedAuthnContext(samlConfiguration.opt("SAML_AUTHN_CONTEXT")));
         }

         if (samlConfiguration.optString("SAML_REQ_BINDING", "GET").equals("POST") && samlConfiguration.optBoolean("SAML_REQUEST_SIGNED", false)) {
            setSignature(authnRequest);
         }

         return authnRequest;
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, null, var7);
         return null;
      }
   }

   public static Issuer generateIssuer(String issuerURL) {
      try {
         Issuer issuer = new IssuerBuilder().buildObject();
         issuer.setValue(issuerURL);
         issuer.setFormat("urn:oasis:names:tc:SAML:2.0:nameid-format:entity");
         return issuer;
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, null, var2);
         return null;
      }
   }

   public static NameIDPolicy generateNameIDPolicy() {
      try {
         NameIDPolicy nameIDPolicy = new NameIDPolicyBuilder().buildObject();
         nameIDPolicy.setFormat("urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified");
         nameIDPolicy.setAllowCreate(Boolean.TRUE);
         return nameIDPolicy;
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, null, var1);
         return null;
      }
   }

   public static RequestedAuthnContext generateRequestedAuthnContext(Object samlAuthnContext) {
      try {
         RequestedAuthnContext requestedAuthnContext = new RequestedAuthnContextBuilder().buildObject();
         requestedAuthnContext.setComparison(AuthnContextComparisonTypeEnumeration.EXACT);
         String customAuthnContextClass = CommonUtil.getProductParamValue("SAML_AUTHN_CONTEXT");
         String[] authnContextArray = new String[]{"urn:oasis:names:tc:SAML:2.0:ac:classes:PasswordProtectedTransport"};
         if (samlAuthnContext != null) {
            authnContextArray = (String[])samlAuthnContext;
         } else if (customAuthnContextClass != null) {
            authnContextArray = customAuthnContextClass.split(",");
         }

         for (String authnContext : authnContextArray) {
            if (authnContext.equalsIgnoreCase("none")) {
               requestedAuthnContext = null;
               break;
            }

            if (EnumUtils.isValidEnum(SAMLAuthnRequestBuilder.AuthnContextClass.class, authnContext)) {
               authnContext = SAMLAuthnRequestBuilder.AuthnContextClass.valueOf(authnContext).getAuthnContextCls();
            }

            AuthnContextClassRef authnContextClass = (AuthnContextClassRef)new AuthnContextClassRefBuilder()
               .buildObject(AuthnContextClassRef.DEFAULT_ELEMENT_NAME);
            authnContextClass.setAuthnContextClassRef(authnContext);
            requestedAuthnContext.getAuthnContextClassRefs().add(authnContextClass);
         }

         return requestedAuthnContext;
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, null, var9);
         return null;
      }
   }

   public static void setSignature(SignableSAMLObject signableSAMLObject) {
      try {
         String shaMethod = "SHA256";
         PrivateKey privateKey = SAMLIDPUtil.getPrivateKeyFromFile(shaMethod);
         X509Certificate x509Certificate = SAMLIDPUtil.getX509Certificate(shaMethod);
         SAMLIDPUtil.setSignature(signableSAMLObject, privateKey, x509Certificate);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while generating the XML signature :: " + var4.getMessage(), (Throwable)var4);
      }
   }

   public static String getSignatureForGetBinding(String queryStr) {
      try {
         Signature signature = Signature.getInstance("SHA256withRSA");
         PrivateKey privatekey = SAMLIDPUtil.getPrivateKeyFromFile("SHA256");
         signature.initSign(privatekey);
         signature.update(queryStr.getBytes());
         byte[] signatureBytes = signature.sign();
         return Base64.encodeBytes(signatureBytes);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while generating Signature :: " + var5.getMessage(), (Throwable)var5);
         return null;
      }
   }

   public static String generateSPMetaData(JSONObject spMetadata) {
      try {
         EntityDescriptor entityDescriptor = generateEntityDescriptor(spMetadata);
         Marshaller marshaller = Configuration.getMarshallerFactory().getMarshaller(entityDescriptor);
         Element authDOM = marshaller.marshall(entityDescriptor);
         StringWriter rspWrt = new StringWriter();
         XMLHelper.writeNode(authDOM, rspWrt);
         return rspWrt.toString();
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, null, var5);
         return null;
      }
   }

   public static EntityDescriptor generateEntityDescriptor(JSONObject spMetadata) {
      try {
         DateTime issueInstant = new DateTime();

         try {
            DefaultBootstrap.bootstrap();
         } catch (Exception var15) {
            LOGGER.log(Level.SEVERE, null, var15);
         }

         EntityDescriptor entityDescriptor = new EntityDescriptorBuilder().buildObject();
         entityDescriptor.setValidUntil(issueInstant.plusDays(1));
         entityDescriptor.setEntityID(spMetadata.optString("ENTITY_ID", null));
         SPSSODescriptorBuilder spssoDescrip = new SPSSODescriptorBuilder();
         SPSSODescriptor spssoDescriptor = spssoDescrip.buildObject();
         spssoDescriptor.addSupportedProtocol("urn:oasis:names:tc:SAML:2.0:protocol");
         spssoDescriptor.setAuthnRequestsSigned(false);
         spssoDescriptor.setWantAssertionsSigned(false);
         SingleLogoutServiceBuilder sloServ = new SingleLogoutServiceBuilder();
         SingleLogoutService sloService = sloServ.buildObject();
         sloService.setBinding("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect");
         sloService.setLocation(spMetadata.optString("LOGOUT_URL", null));
         spssoDescriptor.getSingleLogoutServices().add(sloService);
         NameIDFormatBuilder nameID = new NameIDFormatBuilder();
         NameIDFormat nameIDFormat = nameID.buildObject();
         nameIDFormat.setFormat("urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified");
         spssoDescriptor.getNameIDFormats().add(nameIDFormat);
         AssertionConsumerServiceBuilder acsBuilder = new AssertionConsumerServiceBuilder();
         AssertionConsumerService assertionConService = acsBuilder.buildObject();
         assertionConService.setBinding("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST");
         assertionConService.setLocation(spMetadata.optString("ACS_URL", null));
         assertionConService.setIndex(0);
         spssoDescriptor.getAssertionConsumerServices().add(assertionConService);
         if (spMetadata.optBoolean("SUPPORTED_KEYINFO")) {
            KeyDescriptor keyDescriptor = new KeyDescriptorBuilder().buildObject();
            keyDescriptor.setUse(UsageType.SIGNING);
            String productHome = System.getProperty("server.home");
            File certFile = new File(productHome + File.separator + SSOSAMLConstants.SAML_PUBLIC_CERT256);
            if (!certFile.exists()) {
               SAMLIDPUtil.generateSAMLCertificates();
            }

            String certContent = FileUtil.fileToString(certFile, false);
            keyDescriptor.setKeyInfo(getKeyInfo(certContent));
            spssoDescriptor.getKeyDescriptors().add(keyDescriptor);
         }

         if (spMetadata.optBoolean("REQUIRE_ASSERTION_ENC_KEYINFO")) {
            KeyDescriptor keyDescriptor = new KeyDescriptorBuilder().buildObject();
            keyDescriptor.setUse(UsageType.ENCRYPTION);
            keyDescriptor.setKeyInfo(getKeyInfo(spMetadata.getString("SP_ENC_PUBLIC_KEY")));
            spssoDescriptor.getKeyDescriptors().add(keyDescriptor);
         }

         entityDescriptor.getRoleDescriptors().add(spssoDescriptor);
         return entityDescriptor;
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, null, var16);
         return null;
      }
   }

   private static KeyInfo getKeyInfo(String certContent) throws CertificateExpiredException, Exception {
      KeyInfo keyInfo = new KeyInfoBuilder().buildObject();

      try {
         certContent = certContent.replaceAll("-----BEGIN CERTIFICATE-----", "");
         certContent = certContent.replaceAll("-----END CERTIFICATE-----", "");
         certContent = certContent.replaceAll("[\n|\r]", "");
         certContent = certContent.trim();
         org.opensaml.xml.signature.X509Certificate x509Certificate = new X509CertificateBuilder().buildObject();
         x509Certificate.setValue(certContent);
         X509Data x509Data = new X509DataBuilder().buildObject();
         x509Data.getX509Certificates().add(x509Certificate);
         keyInfo.getX509Datas().add(x509Data);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var4.getMessage(), (Throwable)var4);
      }

      return keyInfo;
   }

   public static JSONObject generateSAMLLogoutRequest(JSONObject samlConfiguration) throws Exception {
      try {
         try {
            DefaultBootstrap.bootstrap();
         } catch (Exception var13) {
            LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var13.getMessage(), (Throwable)var13);
         }

         DateTime issueInstant = new DateTime();
         RandomIdentifierGenerator random = new RandomIdentifierGenerator();
         String requestID = random.generateIdentifier();
         LogoutRequest logoutReq = new LogoutRequestBuilder().buildObject();
         logoutReq.setID(requestID);
         logoutReq.setVersion(SAMLVersion.VERSION_20);
         logoutReq.setIssueInstant(issueInstant);
         logoutReq.setDestination(samlConfiguration.optString("LOGOUT_URL", null));
         logoutReq.setIssuer(generateLogoutIssuer(samlConfiguration.optString("SP_ISSUER_URL", null)));
         logoutReq.setNameID(
            generateLogoutNameID(
               samlConfiguration.optString("SAML_SUBJECT", null),
               samlConfiguration.optString("SP_ISSUER_URL", null),
               samlConfiguration.optString("SAML_NAMEID_FORMAT", null)
            )
         );
         logoutReq.getSessionIndexes().add(getLogoutSessionIndex(samlConfiguration.optString("SAML_SESSION_INDEX", null)));
         samlConfiguration.put("SAML_LOGOUT_REQUEST_ID", requestID);
         Marshaller marshaller = Configuration.getMarshallerFactory().getMarshaller(logoutReq);
         Element logoutDOM = marshaller.marshall(logoutReq);
         StringWriter rspWrt = new StringWriter();
         XMLHelper.writeNode(logoutDOM, rspWrt);
         String messageXML = rspWrt.toString();
         LOGGER.log(Level.INFO, messageXML);
         if (samlConfiguration.optBoolean("IS_SIGNED_SAML_LOGOUT", true)) {
            PrivateKey privateKey = SAMLIDPUtil.getPrivateKeyFromFile("SHA256");
            String signedSAMLLogoutReq = getSignedSAMLMsg(messageXML, requestID, privateKey, "SHA256", "http://www.w3.org/2001/10/xml-exc-c14n#", "NameID");
            messageXML = signedSAMLLogoutReq;
            int indSubStr1 = signedSAMLLogoutReq.indexOf("<ds:SignatureValue>");
            int indSubStr2 = signedSAMLLogoutReq.indexOf("</ds:SignatureValue>");
            samlConfiguration.put("IDP_SAML_REQUEST_SIGNATURE", signedSAMLLogoutReq.substring(indSubStr1 + 19, indSubStr2));
            LOGGER.log(Level.INFO, signedSAMLLogoutReq);
         }

         String encodedStr = org.apache.commons.codec.binary.Base64.encodeBase64String(messageXML.getBytes());
         LOGGER.log(Level.INFO, encodedStr);
         samlConfiguration.put("IDP_SAML_LOGOUT_REQUEST", encodedStr);
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var14.getMessage(), (Throwable)var14);
      }

      return samlConfiguration;
   }

   public static JSONObject generateSAMLLogoutResponse(JSONObject samlConfiguration) throws Exception {
      try {
         try {
            DefaultBootstrap.bootstrap();
         } catch (Exception var11) {
            LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var11.getMessage(), (Throwable)var11);
         }

         DateTime issueInstant = new DateTime();
         RandomIdentifierGenerator random = new RandomIdentifierGenerator();
         String requestID = random.generateIdentifier();
         LogoutResponse logoutResponse = new LogoutResponseBuilder().buildObject();
         logoutResponse.setID(requestID);
         logoutResponse.setInResponseTo(samlConfiguration.optString("SAML_LOGOUT_REQUEST_ID", null));
         logoutResponse.setVersion(SAMLVersion.VERSION_20);
         logoutResponse.setIssueInstant(issueInstant);
         logoutResponse.setDestination(samlConfiguration.optString("LOGOUT_URL", null));
         logoutResponse.setIssuer(generateLogoutIssuer(samlConfiguration.optString("SP_ISSUER_URL", null)));
         logoutResponse.setStatus(generateLogoutStatus(samlConfiguration.optString("SAML_STATUS", null), null));
         Marshaller marshaller = Configuration.getMarshallerFactory().getMarshaller(logoutResponse);
         Element logoutDOM = marshaller.marshall(logoutResponse);
         StringWriter rspWrt = new StringWriter();
         XMLHelper.writeNode(logoutDOM, rspWrt);
         String messageXML = rspWrt.toString();
         LOGGER.log(Level.INFO, messageXML);
         if (samlConfiguration.optBoolean("IS_SIGNED_SAML_LOGOUT", true)) {
            PrivateKey privateKey = SAMLIDPUtil.getPrivateKeyFromFile("SHA256");
            String signedSAMLLogoutReq = getSignedSAMLMsg(messageXML, requestID, privateKey, "SHA256", "http://www.w3.org/2001/10/xml-exc-c14n#", "Status");
            messageXML = signedSAMLLogoutReq;
            LOGGER.log(Level.INFO, signedSAMLLogoutReq);
         }

         String encodedStr = org.apache.commons.codec.binary.Base64.encodeBase64String(messageXML.getBytes());
         LOGGER.log(Level.INFO, encodedStr);
         samlConfiguration.put("IDP_SAML_LOGOUT_RESPONSE", encodedStr);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var12.getMessage(), (Throwable)var12);
      }

      return samlConfiguration;
   }

   private static Issuer generateLogoutIssuer(String issuerURL) throws Exception {
      try {
         Issuer issuer = new IssuerBuilder().buildObject();
         issuer.setValue(issuerURL);
         return issuer;
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var2.getMessage(), (Throwable)var2);
         return null;
      }
   }

   private static NameID generateLogoutNameID(String samlSubject, String issuerUrl, String nameIdFormat) throws Exception {
      try {
         NameID nameId = new NameIDBuilder().buildObject();
         if (!"".equals(nameIdFormat)) {
            nameId.setFormat(nameIdFormat);
         }

         nameId.setValue(samlSubject);
         return nameId;
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, null, var4);
         return null;
      }
   }

   private static SessionIndex getLogoutSessionIndex(String samlSessionIndex) throws Exception {
      try {
         SessionIndex sessionIndex = new SessionIndexBuilder().buildObject();
         sessionIndex.setSessionIndex(samlSessionIndex);
         return sessionIndex;
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var2.getMessage(), (Throwable)var2);
         return null;
      }
   }

   private static Status generateLogoutStatus(String successStatus, String statusMsg) throws Exception {
      try {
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
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var5.getMessage(), (Throwable)var5);
         return null;
      }
   }

   private static String getSignedSAMLMsg(
      String samlLogoutRequest, String responseId, PrivateKey privateKey, String shaMethod, String cnMethod, String elementName
   ) throws CertificateExpiredException, Exception {
      try {
         SAXBuilder builder = new SAXBuilder();
         Document doc = builder.build(new ByteArrayInputStream(samlLogoutRequest.getBytes()));
         org.jdom.Element docRootElement = doc.getRootElement();
         doc = docRootElement.getDocument();
         XMLOutputter xmlOutputter = new XMLOutputter();
         StringWriter elemStrWriter = new StringWriter();
         xmlOutputter.output(doc, elemStrWriter);
         byte[] xmlBytes = elemStrWriter.toString().getBytes();
         DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
         dbf.setNamespaceAware(true);
         Element w3cElement = dbf.newDocumentBuilder().parse(new ByteArrayInputStream(xmlBytes)).getDocumentElement();
         DOMSignContext dsc = new DOMSignContext(privateKey, w3cElement);
         dsc.setDefaultNamespacePrefix("ds");
         Node xmlSigInsertionPoint = null;
         String prefixName = w3cElement.getPrefix();
         if (elementName.equalsIgnoreCase("NameID")) {
            prefixName = "samlp".equalsIgnoreCase(prefixName) ? "saml" : "saml2";
         }

         NodeList nodeList = w3cElement.getElementsByTagName(prefixName + ":" + elementName);
         xmlSigInsertionPoint = nodeList.getLength() > 0 ? nodeList.item(nodeList.getLength() - 1) : null;
         dsc.setNextSibling(xmlSigInsertionPoint);
         w3cElement.setAttributeNS(null, "ID", responseId);
         Attr idAttr = w3cElement.getAttributeNode("ID");
         w3cElement.setIdAttributeNode(idAttr, true);
         XMLSignature signature = getSignature(responseId, shaMethod, cnMethod);
         signature.sign(dsc);
         DOMBuilder domBuilder = new DOMBuilder();
         org.jdom.Element signedElement = domBuilder.build(w3cElement);
         doc.setRootElement((org.jdom.Element)signedElement.detach());
         xmlOutputter = new XMLOutputter();
         return xmlOutputter.outputString(doc);
      } catch (CertificateExpiredException var23) {
         throw new CertificateExpiredException("Expired X-509 Certificate");
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, null, var24);
         var24.printStackTrace();
         return null;
      }
   }

   private static XMLSignature getSignature(String uniqueId, String shaMethod, String cnMethod) throws CertificateExpiredException, Exception {
      XMLSignature signature = null;

      try {
         XMLSignatureFactory sigFactory = XMLSignatureFactory.getInstance("DOM");
         X509Certificate cert = SAMLIDPUtil.getX509Certificate(shaMethod);
         Date sysDate = new Date();
         Date certNotAfter = cert.getNotAfter();
         if (sysDate.compareTo(certNotAfter) > 0) {
            throw new CertificateExpiredException("Expired X-509 Certificate");
         }

         ArrayList<Transform> transforms = new ArrayList<>();
         transforms.add(sigFactory.newTransform("http://www.w3.org/2000/09/xmldsig#enveloped-signature", (TransformParameterSpec)null));
         transforms.add(sigFactory.newTransform(cnMethod, (TransformParameterSpec)null));
         String SHA = "http://www.w3.org/2000/09/xmldsig#sha1";
         String RSA_SHA = "http://www.w3.org/2000/09/xmldsig#rsa-sha1";
         if (shaMethod.equals("SHA256")) {
            SHA = "http://www.w3.org/2001/04/xmlenc#sha256";
            RSA_SHA = "http://www.w3.org/2001/04/xmldsig-more#rsa-sha256";
         }

         Reference ref = sigFactory.newReference("#" + uniqueId, sigFactory.newDigestMethod(SHA, null), transforms, null, null);
         SignatureMethod signatureMethod = sigFactory.newSignatureMethod(RSA_SHA, null);
         CanonicalizationMethod canonicalizationMethod = sigFactory.newCanonicalizationMethod(cnMethod, (C14NMethodParameterSpec)null);
         SignedInfo signedInfo = sigFactory.newSignedInfo(canonicalizationMethod, signatureMethod, Collections.singletonList(ref));
         KeyInfoFactory keyInfoFactory = sigFactory.getKeyInfoFactory();
         javax.xml.crypto.dsig.keyinfo.X509Data x509Data = keyInfoFactory.newX509Data(Collections.singletonList(cert));
         List keyInfoItems = new ArrayList();
         keyInfoItems.add(x509Data);
         javax.xml.crypto.dsig.keyinfo.KeyInfo keyInfo = keyInfoFactory.newKeyInfo(keyInfoItems);
         signature = sigFactory.newXMLSignature(signedInfo, keyInfo);
      } catch (CertificateExpiredException var19) {
         throw new CertificateExpiredException("Expired X-509 Certificate");
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, "EXCEPTION :: " + var20.getMessage(), (Throwable)var20);
      }

      return signature;
   }

   public static enum AuthnContextClass {
      PPT("urn:oasis:names:tc:SAML:2.0:ac:classes:PasswordProtectedTransport", "PasswordProtectedTransport"),
      PASSWORD("urn:oasis:names:tc:SAML:2.0:ac:classes:Password", "Password"),
      UNSPECIFIED("urn:oasis:names:tc:SAML:2.0:ac:classes:unspecified", "Unspecified"),
      X509_CERTIFICATE("urn:oasis:names:tc:SAML:2.0:ac:classes:X509", "X.509 Certificate"),
      TLSClient("urn:oasis:names:tc:SAML:2.0:ac:classes:TLSClient", "TLS Client"),
      KERBEROS("urn:oasis:names:tc:SAML:2.0:ac:classes:Kerberos", "Kerberos"),
      IWA_AUTHN_CTX("urn:federation:authentication:windows", "Windows Authentication"),
      NONE("NONE", "None");

      private final String authnContextCls;
      private final String authnContextClsDispName;

      private AuthnContextClass(String authnContextCls, String authnContextClsDispName) {
         this.authnContextCls = authnContextCls;
         this.authnContextClsDispName = authnContextClsDispName;
      }

      public String getAuthnContextCls() {
         return this.authnContextCls;
      }

      public String getDisplayName() {
         return this.authnContextClsDispName;
      }
   }
}
