package com.adventnet.authentication.saml.logout;

import com.adventnet.authentication.saml.SamlException;
import com.adventnet.authentication.saml.settings.SamlSettings;
import com.adventnet.authentication.saml.util.SamlUtil;
import java.io.IOException;
import java.net.URL;
import java.security.cert.X509Certificate;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.xml.xpath.XPathExpressionException;
import org.apache.commons.lang3.StringUtils;
import org.apache.xml.security.exceptions.XMLSecurityException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class LogoutResponse {
   private HttpServletRequest request;
   private SamlSettings settings;
   private String currentUrl;
   private String logoutResponseString;
   private Document logoutResponseDocument;
   private String id;
   private String inResponseTo;
   private static String logoutResponseTemplate;
   private static final Logger LOGGER = Logger.getLogger(LogoutResponse.class.getName());

   public LogoutResponse(SamlSettings settings, HttpServletRequest request) {
      this.settings = settings;
      String samlLogoutResponse = null;
      if (request != null) {
         this.currentUrl = request.getRequestURL().toString();
         samlLogoutResponse = request.getParameter("SAMLResponse");
         this.request = request;
      }

      if (samlLogoutResponse != null && !samlLogoutResponse.isEmpty()) {
         this.logoutResponseString = SamlUtil.base64decodedInflated(samlLogoutResponse);
         this.logoutResponseDocument = SamlUtil.loadXML(this.logoutResponseString);
      }
   }

   public boolean isValid() {
      String requestId = (String)this.request.getSession().getAttribute("AuthID");

      try {
         if (this.logoutResponseDocument == null) {
            throw new SamlException("SAML Logout Response is not loaded", 13);
         } else if (this.currentUrl != null && !this.currentUrl.isEmpty()) {
            Element rootElement = this.logoutResponseDocument.getDocumentElement();
            rootElement.normalize();
            String responseInResponseTo = rootElement.hasAttribute("InResponseTo") ? rootElement.getAttribute("InResponseTo") : null;
            if (requestId != null && responseInResponseTo != null && !responseInResponseTo.equals(requestId)) {
               throw new SamlException(
                  "The InResponseTo of the Logout Response: "
                     + responseInResponseTo
                     + ", does not match the ID of the Logout request sent by the SP: "
                     + requestId,
                  50
               );
            } else {
               String issuer = this.getIssuer();
               if (issuer != null && !issuer.isEmpty()) {
                  if (rootElement.hasAttribute("Destination")) {
                     String destinationUrl = rootElement.getAttribute("Destination");
                     if (destinationUrl != null && !destinationUrl.isEmpty() && !new URL(destinationUrl).equals(new URL(this.currentUrl))) {
                        throw new SamlException("The LogoutResponse was received at " + this.currentUrl + " instead of " + destinationUrl, 42);
                     }
                  }

                  if (this.settings.validateLogoutRequestSignature()) {
                     if (this.settings.getIdpSingleLogoutServiceBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")) {
                        SamlUtil.validateLogoutDocument(this.settings, this.logoutResponseDocument, "SAMLLogoutRequest");
                     } else {
                        String signature = this.request.getParameter("Signature");
                        if (StringUtils.isEmpty(signature)) {
                           throw new SamlException("Signature param not found", 35);
                        }

                        X509Certificate cert = this.settings.getIdpx509cert();
                        if (cert == null) {
                           throw new SamlException("In order to validate the sign on the Logout Response, the x509cert of the IdP is required", 4);
                        }

                        String signAlg = this.request.getParameter("SigAlg");
                        if (signAlg == null || signAlg.isEmpty()) {
                           signAlg = "http://www.w3.org/2000/09/xmldsig#rsa-sha1";
                        }

                        String signedQuery = "SAMLResponse=" + this.getEncodedParameter("SAMLResponse");
                        String relayState = this.getEncodedParameter("RelayState");
                        if (StringUtils.isNotEmpty(relayState)) {
                           signedQuery = signedQuery + "&RelayState=" + relayState;
                        }

                        String signAlgorithm = this.getEncodedParameter("SigAlg");
                        signAlgorithm = StringUtils.isNotEmpty(signAlgorithm) ? signAlgorithm : SamlUtil.urlEncoder(signAlg);
                        signedQuery = signedQuery + "&SigAlg=" + signAlgorithm;
                        if (!SamlUtil.validateBinarySignature(signedQuery, SamlUtil.base64decoder(signature), cert, signAlg)) {
                           throw new SamlException("Signature validation failed. Logout Response rejected", 36);
                        }
                     }
                  }

                  LOGGER.log(Level.FINE, "LogoutResponse validated --> " + this.logoutResponseString);
                  return true;
               } else {
                  throw new SamlException("Invalid issuer in the Logout Response ", 44);
               }
            }
         } else {
            throw new Exception("The URL of the current host was not established");
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "LogoutResponse invalid --> " + this.logoutResponseString, (Throwable)var11);
         return false;
      }
   }

   private String getEncodedParameter(String name) {
      Matcher matcher = Pattern.compile(Pattern.quote(name) + "=([^&#]+)").matcher(this.request.getQueryString());
      return matcher.find() ? matcher.group(1) : SamlUtil.urlEncoder(this.request.getParameter(name));
   }

   private String getIssuer() throws XPathExpressionException {
      String issuer = null;
      NodeList issuers = SamlUtil.query(this.logoutResponseDocument, "/samlp:LogoutResponse/saml:Issuer", null);
      if (issuers.getLength() == 1) {
         issuer = issuers.item(0).getTextContent();
      }

      return issuer;
   }

   public String getStatus() throws XPathExpressionException {
      String statusCode = null;
      NodeList entries = SamlUtil.query(this.logoutResponseDocument, "/samlp:LogoutResponse/samlp:Status/samlp:StatusCode", null);
      if (entries.getLength() == 1) {
         statusCode = entries.item(0).getAttributes().getNamedItem("Value").getNodeValue();
      }

      return statusCode;
   }

   public void build(String inResponseTo) throws XPathExpressionException, XMLSecurityException {
      this.id = SamlUtil.generateUniqueID();
      this.inResponseTo = inResponseTo;
      Map<String, String> valueMap = this.generateSubstitutor(this.settings);
      this.logoutResponseString = logoutResponseTemplate;

      for (String key : valueMap.keySet()) {
         this.logoutResponseString = this.logoutResponseString.replace(key, valueMap.get(key));
      }

      if (this.settings.getLogoutRequestSigned() && this.settings.getIdpSingleLogoutServiceBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")) {
         this.logoutResponseString = SamlUtil.addSign(
            SamlUtil.convertStringToDocument(this.logoutResponseString),
            this.settings.getSPkey(),
            this.settings.getSPcert(),
            this.settings.getSignatureAlgorithm()
         );
      }
   }

   private Map<String, String> generateSubstitutor(SamlSettings settings) {
      Map<String, String> valueMap = new HashMap<>();
      valueMap.put("id", this.id);
      String issueInstantString = SamlUtil.formatDateTime(System.currentTimeMillis());
      valueMap.put("issueInstant", issueInstantString);
      String destinationStr = "";
      URL slo = settings.getIdpSingleLogoutServiceResponseUrl();
      if (slo != null) {
         destinationStr = " Destination=\"" + slo.toString() + "\"";
      }

      valueMap.put("destinationStr", destinationStr);
      String inResponseStr = "";
      if (this.inResponseTo != null) {
         inResponseStr = " InResponseTo=\"" + this.inResponseTo + "\"";
      }

      valueMap.put("inResponseStr", inResponseStr);
      valueMap.put("issuer", settings.getSpEntityId());
      return valueMap;
   }

   public String getEncodedLogoutResponse() throws IOException {
      return this.settings.getIdpSingleLogoutServiceBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")
         ? SamlUtil.base64encoder(this.logoutResponseString)
         : SamlUtil.deflatedBase64encoded(this.logoutResponseString);
   }

   static {
      StringBuilder template = new StringBuilder();
      template.append("<samlp:LogoutResponse xmlns:samlp=\"urn:oasis:names:tc:SAML:2.0:protocol\" xmlns:saml=\"urn:oasis:names:tc:SAML:2.0:assertion\" ");
      template.append("ID=\"id\" ");
      template.append("Version=\"2.0\" ");
      template.append("IssueInstant=\"issueInstant\"destinationStr inResponseStr >");
      template.append("<saml:Issuer>issuer</saml:Issuer>");
      template.append("<samlp:Status>");
      template.append("<samlp:StatusCode Value=\"urn:oasis:names:tc:SAML:2.0:status:Success\" />");
      template.append("</samlp:Status>");
      template.append("</samlp:LogoutResponse>");
      logoutResponseTemplate = template.toString();
   }
}
