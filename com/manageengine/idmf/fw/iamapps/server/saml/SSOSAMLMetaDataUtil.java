package com.manageengine.idmf.fw.iamapps.server.saml;

import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.namespace.QName;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.opensaml.DefaultBootstrap;
import org.opensaml.saml2.metadata.AssertionConsumerService;
import org.opensaml.saml2.metadata.AttributeConsumingService;
import org.opensaml.saml2.metadata.EntityDescriptor;
import org.opensaml.saml2.metadata.IDPSSODescriptor;
import org.opensaml.saml2.metadata.KeyDescriptor;
import org.opensaml.saml2.metadata.NameIDFormat;
import org.opensaml.saml2.metadata.RequestedAttribute;
import org.opensaml.saml2.metadata.SPSSODescriptor;
import org.opensaml.saml2.metadata.SingleLogoutService;
import org.opensaml.saml2.metadata.SingleSignOnService;
import org.opensaml.saml2.metadata.provider.DOMMetadataProvider;
import org.opensaml.saml2.metadata.provider.MetadataProviderException;
import org.opensaml.xml.Configuration;
import org.opensaml.xml.ConfigurationException;
import org.opensaml.xml.XMLObject;
import org.opensaml.xml.XMLObjectBuilder;
import org.opensaml.xml.io.Marshaller;
import org.opensaml.xml.io.MarshallingException;
import org.opensaml.xml.io.Unmarshaller;
import org.opensaml.xml.io.UnmarshallerFactory;
import org.opensaml.xml.parse.BasicParserPool;
import org.opensaml.xml.security.SecurityException;
import org.opensaml.xml.security.credential.UsageType;
import org.opensaml.xml.security.keyinfo.KeyInfoGenerator;
import org.opensaml.xml.security.x509.BasicX509Credential;
import org.opensaml.xml.security.x509.X509KeyInfoGeneratorFactory;
import org.opensaml.xml.signature.KeyInfo;
import org.opensaml.xml.signature.X509Data;
import org.opensaml.xml.validation.ValidationException;
import org.opensaml.xml.validation.ValidatorSuite;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class SSOSAMLMetaDataUtil extends SSOSAMLConstants {
   private static final Logger LOGGER = Logger.getLogger(SSOSAMLMetaDataUtil.class.getName());
   public static final String SAML2_METADATA_SCHEMA_VALIDATOR = "saml2-metadata-schema-validator";

   public static XMLObject buildXMLObject(QName objectQName) {
      XMLObjectBuilder builder = Configuration.getBuilderFactory().getBuilder(objectQName);
      return builder == null ? null : builder.buildObject(objectQName.getNamespaceURI(), objectQName.getLocalPart(), objectQName.getPrefix());
   }

   public static String getIdPMetadata(JSONObject detail) {
      String metadata = null;

      try {
         EntityDescriptor idpEntityDescriptor = (EntityDescriptor)buildXMLObject(EntityDescriptor.DEFAULT_ELEMENT_NAME);
         idpEntityDescriptor.setEntityID(detail.optString("IDP_LOGIN_URL", null));
         IDPSSODescriptor idpSSODescriptor = (IDPSSODescriptor)buildXMLObject(IDPSSODescriptor.DEFAULT_ELEMENT_NAME);
         idpSSODescriptor.setWantAuthnRequestsSigned(Boolean.FALSE);
         NameIDFormat nameIDFormat = (NameIDFormat)buildXMLObject(NameIDFormat.DEFAULT_ELEMENT_NAME);
         nameIDFormat.setFormat(
            SSOSAMLMetaDataUtil.NameId.valueOf(detail.optString("NAMEID_FORMAT", SSOSAMLMetaDataUtil.NameId.EMAIL_ADDRESS.name())).getStringConstant()
         );
         idpSSODescriptor.getNameIDFormats().add(nameIDFormat);
         SingleLogoutService logoutService = (SingleLogoutService)buildXMLObject(SingleLogoutService.DEFAULT_ELEMENT_NAME);
         String logoutURL = detail.optString("IDP_LOGOUT_URL", null);
         logoutService.setLocation(logoutURL);
         logoutService.setBinding("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST");
         idpSSODescriptor.getSingleLogoutServices().add(logoutService);
         logoutService = (SingleLogoutService)buildXMLObject(SingleLogoutService.DEFAULT_ELEMENT_NAME);
         logoutService.setLocation(logoutURL);
         logoutService.setBinding("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect");
         idpSSODescriptor.getSingleLogoutServices().add(logoutService);
         String singinURL = detail.optString("IDP_LOGIN_URL", null);
         SingleSignOnService ssoService = (SingleSignOnService)buildXMLObject(SingleSignOnService.DEFAULT_ELEMENT_NAME);
         ssoService.setLocation(singinURL);
         ssoService.setBinding("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST");
         idpSSODescriptor.getSingleSignOnServices().add(ssoService);
         ssoService = (SingleSignOnService)buildXMLObject(SingleSignOnService.DEFAULT_ELEMENT_NAME);
         ssoService.setLocation(singinURL);
         ssoService.setBinding("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect");
         idpSSODescriptor.getSingleSignOnServices().add(ssoService);
         ByteArrayInputStream inputStream = new ByteArrayInputStream(detail.optString("CERTIFICATE", null).getBytes());
         CertificateFactory cf = CertificateFactory.getInstance("X.509");
         X509Certificate publicKey = (X509Certificate)cf.generateCertificate(inputStream);
         X509KeyInfoGeneratorFactory keyInfoGeneratorFactory = new X509KeyInfoGeneratorFactory();
         keyInfoGeneratorFactory.setEmitEntityCertificate(true);
         KeyInfoGenerator keyInfoGenerator = keyInfoGeneratorFactory.newInstance();
         KeyDescriptor signKeyDescriptor = (KeyDescriptor)buildXMLObject(KeyDescriptor.DEFAULT_ELEMENT_NAME);
         signKeyDescriptor.setUse(UsageType.SIGNING);
         BasicX509Credential credential = new BasicX509Credential();
         credential.setEntityCertificate(publicKey);

         try {
            signKeyDescriptor.setKeyInfo(keyInfoGenerator.generate(credential));
         } catch (SecurityException var24) {
            LOGGER.log(Level.SEVERE, var24.getMessage(), (Throwable)var24);
         }

         idpSSODescriptor.getKeyDescriptors().add(signKeyDescriptor);
         idpSSODescriptor.addSupportedProtocol("urn:oasis:names:tc:SAML:2.0:protocol");
         idpEntityDescriptor.getRoleDescriptors().add(idpSSODescriptor);
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         DocumentBuilder builder = factory.newDocumentBuilder();
         Document document = builder.newDocument();
         Marshaller out = Configuration.getMarshallerFactory().getMarshaller(idpEntityDescriptor);
         out.marshall(idpEntityDescriptor, document);
         Transformer transformer = TransformerFactory.newInstance().newTransformer();
         StringWriter stringWriter = new StringWriter();
         StreamResult streamResult = new StreamResult(stringWriter);
         DOMSource source = new DOMSource(document);
         transformer.transform(source, streamResult);
         stringWriter.close();
         metadata = stringWriter.toString();
      } catch (ParserConfigurationException var25) {
         LOGGER.log(Level.SEVERE, var25.getMessage(), (Throwable)var25);
      } catch (MarshallingException var26) {
         LOGGER.log(Level.SEVERE, var26.getMessage(), (Throwable)var26);
      } catch (TransformerConfigurationException var27) {
         LOGGER.log(Level.SEVERE, var27.getMessage(), (Throwable)var27);
      } catch (TransformerException var28) {
         LOGGER.log(Level.SEVERE, var28.getMessage(), (Throwable)var28);
      } catch (IOException var29) {
         LOGGER.log(Level.SEVERE, var29.getMessage(), (Throwable)var29);
      } catch (CertificateException var30) {
         LOGGER.log(Level.SEVERE, var30.getMessage(), (Throwable)var30);
      }

      return metadata;
   }

   public static JSONObject parseSPMetadataFile(String file) throws JSONException {
      if (StringUtil.isNullOrEmpty(file)) {
         return null;
      } else {
         JSONObject json = new JSONObject();
         JSONArray assertionConsumerUrls = null;
         String logoutUrls = null;

         try {
            DocumentBuilder documentBuilder = CommonUtil.getSecurityDocumentBuilder();
            Document document = documentBuilder.parse(new InputSource(new StringReader(file)));
            if (!validateMetadataWithSchema(document)) {
               return null;
            }

            String entityId = document.getDocumentElement().getAttribute("entityID");
            DOMMetadataProvider spMetaDataProvider = new DOMMetadataProvider(document.getDocumentElement());
            spMetaDataProvider.setRequireValidMetadata(true);
            spMetaDataProvider.setParserPool(new BasicParserPool());
            spMetaDataProvider.initialize();
            EntityDescriptor entityDescriptor = spMetaDataProvider.getEntityDescriptor(entityId);
            if (Objects.isNull(entityDescriptor)) {
               return null;
            }

            SPSSODescriptor descriptor = entityDescriptor.getSPSSODescriptor("urn:oasis:names:tc:SAML:2.0:protocol");
            if (Objects.isNull(descriptor)) {
               return null;
            }

            if (!descriptor.getSingleLogoutServices().isEmpty()) {
               logoutUrls = ((SingleLogoutService)descriptor.getSingleLogoutServices().get(0)).getLocation();
            }

            List<AssertionConsumerService> assertionServices = descriptor.getAssertionConsumerServices();
            if (!assertionServices.isEmpty()) {
               Set<String> uniqueAcsUrls = new HashSet<>();
               Set<Integer> uniqueIndexSet = new HashSet<>();
               List<JSONObject> acsObjects = new ArrayList<>();
               int order = 0;
               JSONObject defaultAcs = null;

               for (AssertionConsumerService acs : assertionServices) {
                  int index = acs.getIndex();
                  if (!uniqueIndexSet.add(index)) {
                     return null;
                  }

                  if ("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST".equals(acs.getBinding())) {
                     String location = acs.getLocation();
                     if (!uniqueAcsUrls.add(location)) {
                        return null;
                     }

                     try {
                        SSOSAMLUtil.validateURL(location);
                     } catch (Exception var21) {
                        return null;
                     }

                     JSONObject acsObject = new JSONObject();
                     acsObject.put("URL", location);
                     acsObject.put("ORDER", ++order);
                     acsObject.put("INDEX", index);
                     if (Boolean.TRUE.equals(acs.isDefault())) {
                        if (!Objects.isNull(defaultAcs)) {
                           return null;
                        }

                        acsObject.put("IS_DEFAULT", true);
                        defaultAcs = acsObject;
                     } else {
                        acsObject.put("IS_DEFAULT", false);
                        acsObjects.add(acsObject);
                     }
                  }
               }

               acsObjects.sort(Comparator.comparingInt(o -> {
                  return o.getInt("INDEX");
               }));
               List<JSONObject> finalOrdered = new ArrayList<>();
               if (!Objects.isNull(defaultAcs)) {
                  finalOrdered.add(defaultAcs);
               }

               finalOrdered.addAll(acsObjects);

               for (int i = 0; i < finalOrdered.size(); i++) {
                  finalOrdered.get(i).put("ORDER", i + 1);
               }

               if (JSONUtil.isNullOrEmpty(defaultAcs)) {
                  finalOrdered.get(0).put("IS_DEFAULT", true);
               }

               assertionConsumerUrls = new JSONArray();
               finalOrdered.forEach(assertionConsumerUrls::put);
            }

            List<AttributeConsumingService> attributeServices = descriptor.getAttributeConsumingServices();
            if (!attributeServices.isEmpty()) {
               JSONArray jsonAttr = new JSONArray();

               for (RequestedAttribute attribute : attributeServices.get(0).getRequestAttributes()) {
                  String name = attribute.getName();
                  if (SSOSAMLMetaDataUtil.NameIDType.getNameIdType(name) != null) {
                     JSONObject obj = new JSONObject();
                     obj.put("name", attribute.getFriendlyName());
                     obj.put("value", name);
                     jsonAttr.put(obj);
                  }
               }

               json.put("ATTRIBUTES", jsonAttr);
            }

            json.put("ACS_URL", assertionConsumerUrls);
            json.put("SAML_URL", logoutUrls);
            json.put("ISSUER", entityId);
            json.put("NAMEID", SSOSAMLMetaDataUtil.NameId.EMAIL_ADDRESS.getStringConstant());
         } catch (SAXException var22) {
            LOGGER.log(Level.SEVERE, null, var22);
         } catch (IOException var23) {
            LOGGER.log(Level.SEVERE, null, var23);
         } catch (MetadataProviderException var24) {
            LOGGER.log(Level.SEVERE, "Exception while saving metadata to db", (Throwable)var24);
         }

         return json;
      }
   }

   public static JSONObject parseIDPMetadataFile(String file) throws JSONException {
      if (file == null) {
         return null;
      } else {
         JSONObject json = new JSONObject();
         DOMMetadataProvider idpMetaDataProvider = null;
         String login_url = null;
         String logout_url = null;

         try {
            DocumentBuilder docBuilder = CommonUtil.getSecurityDocumentBuilder();
            Document doc = docBuilder.parse(new InputSource(new StringReader(file)));
            String entityId = null;

            try {
               entityId = doc.getDocumentElement().getAttribute("entityID");
               idpMetaDataProvider = new DOMMetadataProvider(doc.getDocumentElement());
               idpMetaDataProvider.setRequireValidMetadata(true);
               idpMetaDataProvider.setParserPool(new BasicParserPool());
               idpMetaDataProvider.initialize();
            } catch (Exception var12) {
               LOGGER.log(Level.SEVERE, null, var12);
            }

            EntityDescriptor entityDescriptor = idpMetaDataProvider.getEntityDescriptor(entityId);
            if (entityDescriptor == null) {
               return null;
            }

            IDPSSODescriptor descriptor = entityDescriptor.getIDPSSODescriptor("urn:oasis:names:tc:SAML:2.0:protocol");
            if (descriptor == null) {
               return null;
            }

            if (!descriptor.getNameIDFormats().isEmpty()) {
               ((NameIDFormat)descriptor.getNameIDFormats().get(0)).getFormat();
            }

            if (descriptor.getSingleSignOnServices().size() > 0) {
               for (SingleSignOnService ssoService : descriptor.getSingleSignOnServices()) {
                  if (ssoService.getBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect")) {
                     login_url = ssoService.getLocation();
                     break;
                  }
               }
            }

            if (descriptor.getSingleLogoutServices().size() > 0) {
               for (SingleLogoutService logoutService : descriptor.getSingleLogoutServices()) {
                  if (logoutService.getBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect")) {
                     logout_url = logoutService.getLocation();
                     break;
                  }
               }
            }

            String certStr = getCertificate(descriptor);
            if (certStr != null) {
               json.put("CERTIFICATE", certStr);
            }

            json.put("LOGIN_URL", login_url);
            json.put("LOGOUT_URL", logout_url);
            json.put("ISSUER", entityId);
            json.put("NAMEID", SSOSAMLMetaDataUtil.NameId.EMAIL_ADDRESS.getStringConstant());
         } catch (SAXException var13) {
            LOGGER.log(Level.SEVERE, null, var13);
         } catch (IOException var14) {
            LOGGER.log(Level.SEVERE, null, var14);
         } catch (MetadataProviderException var15) {
            LOGGER.log(Level.SEVERE, "Exception while saving metadata to db", (Throwable)var15);
         }

         return json;
      }
   }

   public static String getCertificate(IDPSSODescriptor descriptor) {
      try {
         List<KeyDescriptor> keyDescriptorsList = descriptor.getKeyDescriptors();
         if (!keyDescriptorsList.isEmpty()) {
            KeyDescriptor keyDescriptor = null;

            for (int i = 0; i < keyDescriptorsList.size(); i++) {
               if (keyDescriptorsList.get(i).getUse() == UsageType.SIGNING) {
                  keyDescriptor = keyDescriptorsList.get(i);
                  break;
               }
            }

            KeyInfo keyInfo = keyDescriptor.getKeyInfo();
            List<X509Data> x509DatasList = keyInfo.getX509Datas();
            X509Data x509Data = null;

            for (int ix = 0; ix < x509DatasList.size(); ix++) {
               if (x509DatasList.get(ix).getX509Certificates().size() > 0) {
                  x509Data = x509DatasList.get(ix);
                  break;
               }
            }

            org.opensaml.xml.signature.X509Certificate cert = (org.opensaml.xml.signature.X509Certificate)x509Data.getX509Certificates().get(0);
            return cert.getValue();
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, null, var7);
      }

      return null;
   }

   public static boolean validateMetadataWithSchema(Document document) {
      try {
         Element rootElement = document.getDocumentElement();
         UnmarshallerFactory unmarshallerFactory = org.opensaml.Configuration.getUnmarshallerFactory();
         Unmarshaller unmarshaller = unmarshallerFactory.getUnmarshaller(rootElement);
         if (Objects.isNull(unmarshaller)) {
            return false;
         }

         XMLObject xmlObject = unmarshaller.unmarshall(rootElement);
         ValidatorSuite validatorSuite = org.opensaml.Configuration.getValidatorSuite("saml2-metadata-schema-validator");
         validatorSuite.validate(xmlObject);
         return true;
      } catch (ValidationException var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while validating Metadata file :: {0}", var6.getMessage());
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while validating the Metadata File", (Throwable)var7);
      }

      return false;
   }

   static {
      try {
         DefaultBootstrap.bootstrap();
      } catch (ConfigurationException var1) {
         LOGGER.log(Level.SEVERE, "Error while initializing SAML library", (Throwable)var1);
      }
   }

   public static enum NameIDType {
      NameIDTypeFirstName("FIRST_NAME", "first_name", 2),
      NameIDTypeFullName("FULL_NAME", "full_name", 4),
      NameIDTypeEmail("EMAIL_ID", "email", 1),
      NameIDTypeLastName("LAST_NAME", "last_name", 3);

      private String nameId;
      private String stringValue;
      private int intValue;

      private NameIDType(String nameId, String stringValue, int intValue) {
         this.nameId = nameId;
         this.stringValue = stringValue;
         this.intValue = intValue;
      }

      String getStringValue() {
         return this.stringValue;
      }

      int getIntValue() {
         return this.intValue;
      }

      String getNameId() {
         return this.nameId;
      }

      public static SSOSAMLMetaDataUtil.NameIDType getNameIdType(String stringValue) {
         for (SSOSAMLMetaDataUtil.NameIDType value : values()) {
            if (value.stringValue.equals(stringValue)) {
               return value;
            }
         }

         return null;
      }

      static SSOSAMLMetaDataUtil.NameIDType getNameIdType(int intValue) {
         for (SSOSAMLMetaDataUtil.NameIDType value : values()) {
            if (value.intValue == intValue) {
               return value;
            }
         }

         return null;
      }
   }

   public static enum NameId {
      UNSPECIFIED(1, "urn:oasis:names:tc:SAML:1.1:nameid-format:unspecified", "Unspecified"),
      EMAIL_ADDRESS(2, "urn:oasis:names:tc:SAML:1.1:nameid-format:emailAddress", "Email Address"),
      PERSISTENCE(4, "urn:oasis:names:tc:SAML:2.0:nameid-format:persistent", "Persistent"),
      TRANSIENT(8, "urn:oasis:names:tc:SAML:2.0:nameid-format:transient", "Transient"),
      X509_SUBJECT(16, "urn:oasis:names:tc:SAML:1.1:nameid-format:X509SubjectName", "X509 subject"),
      WIN_DOMAIN_QUALIFIED(32, "urn:oasis:names:tc:SAML:1.1:nameid-format:WindowsDomainQualifiedName", "Windows domain qualified name"),
      KERBEROS(64, "urn:oasis:names:tc:SAML:2.0:nameid-format:kerberos", "Kerberos"),
      ENTITY(128, "urn:oasis:names:tc:SAML:2.0:nameid-format:entity", "Entity");

      int bitValue;
      String stringConstant;
      String displayName;

      private NameId(int i, String s, String formattedNameIDStr) {
         this.bitValue = i;
         this.stringConstant = s;
         this.displayName = formattedNameIDStr;
      }

      public String getStringConstant() {
         return this.stringConstant;
      }

      public int getBitValue() {
         return this.bitValue;
      }

      public String getDisplayName() {
         return this.displayName;
      }
   }
}
