package com.adventnet.authentication.saml.settings;

import com.adventnet.authentication.saml.util.SamlUtil;
import java.io.IOException;
import java.net.URL;
import java.security.cert.CertificateEncodingException;
import java.security.cert.X509Certificate;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.codec.binary.Base64;

public class Metadata {
   private final String metadataString;
   private static final Logger LOGGER = Logger.getLogger(Metadata.class.getName());
   private static Properties spProps = new Properties();
   private static String metadataTemplate;

   /** @deprecated */
   public Metadata() throws Exception {
      this(null);
   }

   public Metadata(HttpServletRequest request) throws Exception {
      spProps.putAll(SamlUtil.getSamlAuthHandler().getSPSettings(request));
      Map<String, String> valueMap = this.generateSubstitutor();
      String unsignedMetadataString = metadataTemplate;

      for (String key : valueMap.keySet()) {
         unsignedMetadataString = unsignedMetadataString.replaceFirst(key, valueMap.get(key));
      }

      LOGGER.log(Level.FINE, "metadata --> " + unsignedMetadataString);
      this.metadataString = unsignedMetadataString;
   }

   private Map<String, String> generateSubstitutor() throws CertificateEncodingException, IOException {
      SamlSettings settings = new SamlSettings(spProps);
      Map<String, String> valueMap = new HashMap<>();
      valueMap.put("id", SamlUtil.generateUniqueID());
      valueMap.put("spEntityId", settings.getSpEntityId());
      valueMap.put("strAuthnsign", String.valueOf(settings.getAuthnRequestsSigned()));
      valueMap.put("spAssertionConsumerServiceBinding", settings.getSpAssertionConsumerServiceBinding());
      valueMap.put("spAssertionConsumerServiceUrl", settings.getSpAssertionConsumerServiceUrl().toString());
      valueMap.put("sls", this.toSLSXml(settings.getSpSingleLogoutServiceUrl(), settings.getSpSingleLogoutServiceBinding()));
      valueMap.put("strKeyDescriptor", this.toX509KeyDescriptorsXML(settings.getSPcert()));
      return valueMap;
   }

   private String toSLSXml(URL spSingleLogoutServiceUrl, String spSingleLogoutServiceBinding) {
      StringBuilder slsXml = new StringBuilder();
      if (spSingleLogoutServiceUrl != null) {
         slsXml.append("<md:SingleLogoutService Binding=\"" + spSingleLogoutServiceBinding + "\"");
         slsXml.append(" Location=\"" + spSingleLogoutServiceUrl.toString() + "\"/>");
      }

      return slsXml.toString();
   }

   private String toX509KeyDescriptorsXML(X509Certificate cert) throws CertificateEncodingException {
      StringBuilder keyDescriptorXml = new StringBuilder();
      if (cert != null) {
         Base64 encoder = new Base64(64);
         byte[] encodedCert = cert.getEncoded();
         String certString = new String(encoder.encode(encodedCert));
         keyDescriptorXml.append("<md:KeyDescriptor use=\"signing\">");
         keyDescriptorXml.append("<ds:KeyInfo xmlns:ds=\"http://www.w3.org/2000/09/xmldsig#\">");
         keyDescriptorXml.append("<ds:X509Data>");
         keyDescriptorXml.append("<ds:X509Certificate>" + certString + "</ds:X509Certificate>");
         keyDescriptorXml.append("</ds:X509Data>");
         keyDescriptorXml.append("</ds:KeyInfo>");
         keyDescriptorXml.append("</md:KeyDescriptor>");
      }

      return keyDescriptorXml.toString();
   }

   public final String getMetadataString() {
      return this.metadataString;
   }

   static {
      StringBuilder template = new StringBuilder();
      template.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
      template.append("<md:EntityDescriptor xmlns:md=\"urn:oasis:names:tc:SAML:2.0:metadata\"");
      template.append(" entityID=\"spEntityId\"");
      template.append(" ID=\"id\">");
      template.append(
         "<md:SPSSODescriptor AuthnRequestsSigned=\"strAuthnsign\" WantAssertionsSigned=\"true\" protocolSupportEnumeration=\"urn:oasis:names:tc:SAML:2.0:protocol\">"
      );
      template.append("strKeyDescriptor");
      template.append("sls");
      template.append("<md:AssertionConsumerService Binding=\"spAssertionConsumerServiceBinding\"");
      template.append(" Location=\"spAssertionConsumerServiceUrl\"");
      template.append(" index=\"1\"/>");
      template.append("</md:SPSSODescriptor>");
      template.append("</md:EntityDescriptor>");
      metadataTemplate = template.toString();
   }
}
