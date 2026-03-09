package com.adventnet.authentication.saml.logout;

import com.adventnet.authentication.saml.SamlException;
import com.adventnet.authentication.saml.settings.SamlSettings;
import com.adventnet.authentication.saml.util.SamlUtil;
import java.io.IOException;
import java.net.URL;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathExpressionException;
import org.apache.commons.lang3.StringUtils;
import org.apache.xml.security.exceptions.XMLSecurityException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class LogoutRequest {
   private String id;
   private final SamlSettings settings;
   private String nameID;
   private String currentUrl;
   private String logoutRequestString;
   private HttpServletRequest request;
   private static final String SAML_DATE_FORMAT = "yyyy-MM-dd'T'HH:mm:ss'Z'";
   private static final Logger LOGGER = Logger.getLogger(LogoutRequest.class.getName());
   private static String logoutRequestTemplate;

   public LogoutRequest(SamlSettings settings, HttpServletRequest request) {
      this.settings = settings;
      String samlLogoutRequest = null;
      if (request != null) {
         samlLogoutRequest = request.getParameter("SAMLRequest");
         this.currentUrl = request.getRequestURL().toString();
         this.request = request;
      }

      if (samlLogoutRequest == null) {
         this.logoutRequestString = logoutRequestTemplate;
         this.id = SamlUtil.generateUniqueID();
         Map<String, String> valueMap = this.generateSubstitutor(settings);

         for (String key : valueMap.keySet()) {
            Pattern pattern = Pattern.compile(key);
            Matcher matcher = pattern.matcher(this.logoutRequestString);
            this.logoutRequestString = matcher.replaceFirst(Matcher.quoteReplacement(valueMap.get(key)));
         }

         try {
            if (settings.getLogoutRequestSigned() && settings.getIdpSingleLogoutServiceBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")) {
               this.logoutRequestString = SamlUtil.addSign(
                  SamlUtil.convertStringToDocument(this.logoutRequestString), settings.getSPkey(), settings.getSPcert(), settings.getSignatureAlgorithm()
               );
            }
         } catch (XPathExpressionException var9) {
            var9.printStackTrace();
         } catch (XMLSecurityException var10) {
            var10.printStackTrace();
         }

         LOGGER.log(Level.FINE, "Logout request to be sent to IDP :: " + this.logoutRequestString);
      } else {
         this.logoutRequestString = SamlUtil.base64decodedInflated(samlLogoutRequest);
         this.id = getId(this.logoutRequestString);
      }
   }

   public Boolean isValid() throws Exception {
      Long currentTimeInMillis = System.currentTimeMillis();

      try {
         if (this.logoutRequestString == null || this.logoutRequestString.isEmpty()) {
            throw new SamlException("SAML Logout Request is not loaded", 13);
         } else if (this.request == null) {
            throw new Exception("The HttpRequest of the current host was not established");
         } else if (this.currentUrl != null && !this.currentUrl.isEmpty()) {
            Document logoutRequestDocument = SamlUtil.loadXML(this.logoutRequestString);
            Element rootElement = logoutRequestDocument.getDocumentElement();
            rootElement.normalize();
            if (rootElement.hasAttribute("NotOnOrAfter")) {
               String notOnOrAfter = rootElement.getAttribute("NotOnOrAfter");
               Date notOnOrAfterDate = SamlUtil.parseDate(notOnOrAfter);
               Long notOnOrAfterInMillis = notOnOrAfterDate.getTime();
               if (notOnOrAfterInMillis < currentTimeInMillis) {
                  throw new SamlException("Could not validate timestamp: expired. Check system clock.", 51);
               }
            }

            if (rootElement.hasAttribute("Destination")) {
               String destinationUrl = rootElement.getAttribute("Destination");
               if (destinationUrl != null && !destinationUrl.isEmpty() && !new URL(destinationUrl).equals(new URL(this.currentUrl))) {
                  throw new SamlException("The LogoutRequest was received at " + this.currentUrl + " instead of " + destinationUrl, 42);
               }
            }

            this.getNameId(logoutRequestDocument);
            String issuer = getIssuer(logoutRequestDocument);
            if (issuer != null && !issuer.isEmpty()) {
               if (this.settings.validateLogoutRequestSignature()) {
                  if (this.settings.getIdpSingleLogoutServiceBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")) {
                     SamlUtil.validateLogoutDocument(this.settings, logoutRequestDocument, "SAMLLogoutRequest");
                  } else {
                     String signature = this.request.getParameter("Signature");
                     if (StringUtils.isEmpty(signature)) {
                        throw new SamlException("In order to validate the sign on the Logout Response, the x509cert of the IdP is required", 35);
                     }

                     X509Certificate cert = this.settings.getIdpx509cert();
                     if (cert == null) {
                        throw new SamlException("In order to validate the sign on the Logout Request, the x509cert of the IdP is required", 4);
                     }

                     String signAlg = this.request.getParameter("SigAlg");
                     if (signAlg == null || signAlg.isEmpty()) {
                        signAlg = "http://www.w3.org/2000/09/xmldsig#rsa-sha1";
                     }

                     String signedQuery = "SAMLRequest=" + this.getEncodedParameter("SAMLRequest");
                     String relayState = this.getEncodedParameter("RelayState");
                     if (relayState != null && !relayState.isEmpty()) {
                        signedQuery = signedQuery + "&RelayState=" + relayState;
                     }

                     String signAlgorithm = this.getEncodedParameter("SigAlg");
                     signAlgorithm = StringUtils.isNotEmpty(signAlgorithm) ? signAlgorithm : SamlUtil.urlEncoder(signAlg);
                     signedQuery = signedQuery + "&SigAlg=" + signAlgorithm;
                     if (!SamlUtil.validateBinarySignature(signedQuery, SamlUtil.base64decoder(signature), cert, signAlg)) {
                        throw new SamlException("Signature validation failed. Logout Request rejected", 36);
                     }
                  }
               }

               LOGGER.log(Level.FINE, "LogoutRequest validated --> " + this.logoutRequestString);
               return true;
            } else {
               throw new SamlException(String.format("Invalid issuer in the Logout Request"), 44);
            }
         } else {
            throw new Exception("The URL of the current host was not established");
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "LogoutRequest invalid --> " + this.logoutRequestString, (Throwable)var11);
         return false;
      }
   }

   private String getEncodedParameter(String name) {
      Matcher matcher = Pattern.compile(Pattern.quote(name) + "=([^&#]+)").matcher(this.request.getQueryString());
      return matcher.find() ? matcher.group(1) : SamlUtil.urlEncoder(this.request.getParameter(name));
   }

   private static String getIssuer(Document samlLogoutRequestDocument) throws XPathExpressionException {
      String issuer = null;
      NodeList nodes = SamlUtil.query(samlLogoutRequestDocument, "/samlp:LogoutRequest/saml:Issuer", null);
      if (nodes.getLength() == 1) {
         issuer = nodes.item(0).getTextContent();
      }

      return issuer;
   }

   private String getNameId(Document samlLogoutRequestDocument) throws Exception {
      Map<String, String> nameIdData = getNameIdData(samlLogoutRequestDocument);
      LOGGER.log(Level.FINE, "LogoutRequest has NameID --> " + nameIdData.get("Value"));
      return nameIdData.get("Value");
   }

   private static Map<String, String> getNameIdData(Document samlLogoutRequestDocument) throws Exception {
      NodeList nameIdNodes = SamlUtil.query(samlLogoutRequestDocument, "/samlp:LogoutRequest/saml:NameID", null);
      if (nameIdNodes != null && nameIdNodes.getLength() == 1) {
         Element nameIdElem = (Element)nameIdNodes.item(0);
         HashMap nameIdData = new HashMap();
         if (nameIdElem != null) {
            nameIdData.put("Value", nameIdElem.getTextContent());
            if (nameIdElem.hasAttribute("Format")) {
               nameIdData.put("Format", nameIdElem.getAttribute("Format"));
            }

            if (nameIdElem.hasAttribute("SPNameQualifier")) {
               nameIdData.put("SPNameQualifier", nameIdElem.getAttribute("SPNameQualifier"));
            }

            if (nameIdElem.hasAttribute("NameQualifier")) {
               nameIdData.put("NameQualifier", nameIdElem.getAttribute("NameQualifier"));
            }
         }

         return nameIdData;
      } else {
         throw new SamlException("No name id found in Logout Request.", 38);
      }
   }

   private static String getId(String samlLogoutRequestString) {
      Document doc = SamlUtil.loadXML(samlLogoutRequestString);
      return getId(doc);
   }

   private static String getId(Document samlLogoutRequestDocument) {
      String id = null;

      try {
         Element rootElement = samlLogoutRequestDocument.getDocumentElement();
         rootElement.normalize();
         id = rootElement.getAttribute("ID");
      } catch (Exception var3) {
      }

      return id;
   }

   private Map<String, String> generateSubstitutor(SamlSettings settings) {
      Map<String, String> valueMap = new HashMap<>();
      valueMap.put("id", this.id);
      SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
      sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
      String issueInstantString = sdf.format(new Date());
      valueMap.put("issueInstant", issueInstantString);
      String destinationStr = "";
      URL slo = settings.getIdpSingleLogoutServiceUrl();
      if (slo != null) {
         destinationStr = " Destination=\"" + slo.toString() + "\"";
      }

      valueMap.put("destinationStr", destinationStr);
      valueMap.put("issuer", settings.getSpEntityId());
      String nameIdFormat = null;
      this.nameID = (String)this.request.getSession().getAttribute("saml.nameID");
      nameIdFormat = (String)this.request.getSession().getAttribute("saml.nameIDFormat");
      String nameIdStr = generateNameId(this.nameID, null, nameIdFormat);
      valueMap.put("nameIdStr", nameIdStr);
      String sessionIndex = (String)this.request.getSession().getAttribute("sessionIndex");
      String sessionIndexStr = "";
      if (StringUtils.isNotEmpty(sessionIndex)) {
         sessionIndexStr = " <samlp:SessionIndex>" + sessionIndex + "</samlp:SessionIndex>";
      }

      valueMap.put("sessionIndexStr", sessionIndexStr);
      return valueMap;
   }

   private static String generateNameId(String value, String spnq, String format) {
      String res = null;

      try {
         DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
         dbf.setNamespaceAware(true);
         Document doc = dbf.newDocumentBuilder().newDocument();
         Element nameId = doc.createElement("saml:NameID");
         if (spnq != null && !spnq.isEmpty()) {
            nameId.setAttribute("SPNameQualifier", spnq);
         }

         if (format != null && !format.isEmpty()) {
            nameId.setAttribute("Format", format);
         }

         nameId.appendChild(doc.createTextNode(value));
         doc.appendChild(nameId);
         res = SamlUtil.convertDocumentToString(doc);
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error executing generateNameId: " + var7.getMessage(), (Throwable)var7);
      }

      return res;
   }

   public String getEncodedLogoutRequest() throws IOException {
      return this.settings.getIdpSingleLogoutServiceBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")
         ? SamlUtil.base64encoder(this.logoutRequestString)
         : SamlUtil.deflatedBase64encoded(this.logoutRequestString);
   }

   public String getID() {
      return this.id;
   }

   static {
      StringBuilder template = new StringBuilder();
      template.append("<samlp:LogoutRequest xmlns:samlp=\"urn:oasis:names:tc:SAML:2.0:protocol\" xmlns:saml=\"urn:oasis:names:tc:SAML:2.0:assertion\" ");
      template.append("ID=\"id\" ");
      template.append("Version=\"2.0\" ");
      template.append("IssueInstant=\"issueInstant\"destinationStr >");
      template.append("<saml:Issuer>issuer</saml:Issuer>");
      template.append("nameIdStr");
      template.append("sessionIndexStr</samlp:LogoutRequest>");
      logoutRequestTemplate = template.toString();
   }
}
