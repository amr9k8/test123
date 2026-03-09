package com.adventnet.authentication.saml;

import com.adventnet.authentication.saml.logout.LogoutRequest;
import com.adventnet.authentication.saml.logout.LogoutResponse;
import com.adventnet.authentication.saml.settings.SamlSettings;
import com.adventnet.authentication.saml.util.Constants;
import com.adventnet.authentication.saml.util.SamlUtil;
import com.adventnet.iam.xss.IAMEncoder;
import com.adventnet.persistence.PersistenceInitializer;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.MalformedURLException;
import java.net.URISyntaxException;
import java.net.URL;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.SignatureException;
import java.security.cert.X509Certificate;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.XPathExpressionException;
import org.apache.commons.lang3.StringUtils;
import org.apache.xml.security.exceptions.XMLSecurityException;
import org.w3c.dom.DOMException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

public class Auth {
   private static final Logger LOGGER = Logger.getLogger(Auth.class.getName());
   private static final String SAML_DATE_FORMAT = "yyyy-MM-dd'T'HH:mm:ss'Z'";
   private SamlSettings settings;
   private HttpServletResponse response;
   private HttpServletRequest request;
   private boolean authenticated = false;
   private String samlResponseString;
   private Document samlResponseDocument;
   private Map<String, String> userDetails;
   private Map<String, List<String>> attributes;
   private static String authRequestTemplate;
   private static String sessionIndex;
   private static final String SAML_TEMP_COOKIE = PersistenceInitializer.getConfigurationValue("samlcookie") == null
      ? "samlInResponseTo"
      : PersistenceInitializer.getConfigurationValue("samlcookie");

   public Auth(SamlSettings settings, HttpServletRequest request, HttpServletResponse response) throws SamlException {
      this.settings = settings;
      this.request = request;
      this.response = response;
      List<String> settingsErrors = settings.checkSettings();
      if (settingsErrors.isEmpty()) {
         LOGGER.log(Level.FINE, "Settings validated");
      } else {
         StringBuilder errorMsg = new StringBuilder("Invalid settings :: ");

         for (String s : settingsErrors) {
            errorMsg.append(s);
            errorMsg.append(",");
         }

         LOGGER.log(Level.SEVERE, errorMsg.toString());
         throw new SamlException(errorMsg.toString(), 2);
      }
   }

   public void login() throws IOException, XPathExpressionException, XMLSecurityException {
      Map<String, String> parameters = new HashMap<>();
      String id = SamlUtil.generateUniqueID();
      Calendar cal = Calendar.getInstance();
      String authRequest = this.getAuthnRequest(this.generateSubstitutor(this.settings, id, cal));
      if (this.settings.getAuthnRequestsSigned()) {
         if (this.settings.getIdpAuthnRequestBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")) {
            authRequest = SamlUtil.addSign(
               SamlUtil.convertStringToDocument(authRequest), this.settings.getSPkey(), this.settings.getSPcert(), this.settings.getSignatureAlgorithm()
            );
            authRequest = this.getEncodedAuthnRequest(authRequest);
         } else {
            authRequest = this.getEncodedAuthnRequest(authRequest);
            String sigAlg = this.settings.getSignatureAlgorithm();
            String signature = this.buildSignature(authRequest, sigAlg, "SAMLRequest");
            parameters.put("SigAlg", sigAlg);
            parameters.put("Signature", signature);
         }
      } else {
         authRequest = this.getEncodedAuthnRequest(authRequest);
      }

      parameters.put("SAMLRequest", authRequest);
      String ssoUrl = this.settings.getIdpSingleSignOnServiceUrl().toString();
      Cookie samlTempCookie = new Cookie(SAML_TEMP_COOKIE, id);
      samlTempCookie.setPath("/");
      samlTempCookie.setHttpOnly(true);
      samlTempCookie.setMaxAge(-1);
      samlTempCookie.setSecure(this.request.getScheme().equals("https"));
      this.response.addCookie(samlTempCookie);
      SamlUtil.sendRedirect(this.response, ssoUrl, parameters);
   }

   private String buildSignature(String samlMessage, String signAlgorithm, String type) {
      String signature = "";
      PrivateKey key = this.settings.getSPkey();
      String msg = type + "=" + SamlUtil.urlEncoder(samlMessage);
      if (StringUtils.isEmpty(signAlgorithm)) {
         signAlgorithm = "http://www.w3.org/2000/09/xmldsig#rsa-sha1";
      }

      msg = msg + "&SigAlg=" + SamlUtil.urlEncoder(signAlgorithm);

      try {
         return SamlUtil.base64encoder(SamlUtil.sign(msg, key, signAlgorithm));
      } catch (NoSuchAlgorithmException | SignatureException | InvalidKeyException var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while calculating the signature", (Throwable)var8);
         throw new IllegalArgumentException("Exception occurred while calculating the signature", var8);
      }
   }

   private String getEncodedAuthnRequest(String authRequest) throws IOException {
      return SamlUtil.deflatedBase64encoded(authRequest);
   }

   private String getAuthnRequest(Map<String, String> valueMap) {
      String authReq = authRequestTemplate;

      for (String key : valueMap.keySet()) {
         authReq = authReq.replace(key, valueMap.get(key));
      }

      return authReq;
   }

   private Map<String, String> generateSubstitutor(SamlSettings settings, String id, Calendar cal) {
      Map<String, String> valueMap = new HashMap<>();
      String destinationStr = "";
      URL sso = settings.getIdpSingleSignOnServiceUrl();
      if (sso != null) {
         destinationStr = " Destination=\"" + sso.toString() + "\"";
      }

      valueMap.put("{destinationStr}", destinationStr);
      String nameIDPolicyFormat = settings.getIdpNameIDFormat();
      String nameIDPolicyStr = "<samlp:NameIDPolicy Format=\"" + nameIDPolicyFormat + "\" />";
      valueMap.put("{nameIDPolicyStr}", nameIDPolicyStr);
      SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
      sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
      String issueInstantString = sdf.format(new Date());
      valueMap.put("{issueInstant}", issueInstantString);
      valueMap.put("{id}", id);
      valueMap.put("{assertionConsumerServiceURL}", String.valueOf(settings.getSpAssertionConsumerServiceUrl()));
      valueMap.put("{spEntityid}", settings.getSpEntityId());
      return valueMap;
   }

   public void processResponse() throws Exception {
      this.authenticated = false;
      String samlResponseParameter = this.request.getParameter("SAMLResponse");
      if (samlResponseParameter != null) {
         if (samlResponseParameter.length() > 50000) {
            throw new SamlException("SAML Response has exceed max length value", 54);
         } else {
            this.loadXmlFromBase64(samlResponseParameter);
            LOGGER.log(Level.FINE, "SAML RESPONSE :: " + this.samlResponseString);

            try {
               this.validateResponse();
            } catch (Exception var3) {
               var3.printStackTrace();
               LOGGER.log(Level.SEVERE, "processResponse error. invalid_response --> " + samlResponseParameter);
               throw var3;
            }

            this.userDetails = SamlUtil.getUserDetails(this.samlResponseDocument);
            this.attributes = SamlUtil.getAttributes(this.samlResponseDocument);
            this.authenticated = true;
            LOGGER.log(Level.FINE, "processResponse success --> " + samlResponseParameter);
         }
      } else {
         String errorMsg = "SAML Response not found, Only supported HTTP_POST Binding";
         LOGGER.log(Level.SEVERE, "processResponse error." + errorMsg);
         throw new SamlException(errorMsg, 8);
      }
   }

   public final boolean isAuthenticated() {
      return this.authenticated;
   }

   public Map<String, List<String>> getAttributes() throws XPathExpressionException, SamlException {
      if (this.authenticated) {
         return this.attributes;
      } else {
         return !this.authenticated && this.samlResponseDocument == null ? null : SamlUtil.getAttributes(this.samlResponseDocument);
      }
   }

   private Date getSessionNotOnOrAfter() throws XPathExpressionException, ParseException {
      String notOnOrAfter = null;
      NodeList entries = this.queryAssertion("/saml:AuthnStatement[@SessionNotOnOrAfter]");
      if (entries.getLength() > 0) {
         notOnOrAfter = entries.item(0).getAttributes().getNamedItem("SessionNotOnOrAfter").getNodeValue();
         return SamlUtil.parseDate(notOnOrAfter);
      } else {
         return null;
      }
   }

   public String getNameIdFormat() throws Exception {
      if (this.authenticated) {
         return this.userDetails.get("nameFormat");
      } else {
         return !this.authenticated && this.samlResponseDocument == null ? null : SamlUtil.getUserDetails(this.samlResponseDocument).get("nameFormat");
      }
   }

   public String getNameId() {
      if (this.authenticated) {
         return this.userDetails.get("userName");
      } else if (!this.authenticated && this.samlResponseDocument == null) {
         return null;
      } else {
         try {
            return SamlUtil.getUserDetails(this.samlResponseDocument).get("userName");
         } catch (Exception var2) {
            LOGGER.log(Level.WARNING, "Exception occurred while retrieving user name from the SamlResonse");
            return null;
         }
      }
   }

   public String getSessionIndex() {
      return this.authenticated ? sessionIndex : null;
   }

   private NodeList queryAssertion(String assertionXpath) throws XPathExpressionException {
      String assertionExpr = "/saml:Assertion";
      String signatureExpr = "ds:Signature/ds:SignedInfo/ds:Reference";
      String signedAssertionQuery = "/samlp:Response/saml:Assertion/ds:Signature/ds:SignedInfo/ds:Reference";
      NodeList nodeList = this.query(signedAssertionQuery, null);
      String nameQuery;
      if (nodeList.getLength() == 0) {
         String signedMessageQuery = "/samlp:Response/ds:Signature/ds:SignedInfo/ds:Reference";
         nodeList = this.query(signedMessageQuery, null);
         if (nodeList.getLength() != 1) {
            nameQuery = "/samlp:Response";
         } else {
            Node responseReferenceNode = nodeList.item(0);
            String responseId = responseReferenceNode.getAttributes().getNamedItem("URI").getNodeValue();
            if (responseId != null && !responseId.isEmpty()) {
               responseId = responseId.substring(1);
            } else {
               responseId = responseReferenceNode.getParentNode().getParentNode().getParentNode().getAttributes().getNamedItem("ID").getNodeValue();
            }

            nameQuery = "/samlp:Response[@ID='" + responseId + "']";
         }

         nameQuery = nameQuery + "/saml:Assertion";
      } else {
         Node assertionReferenceNode = nodeList.item(0);
         String assertionId = assertionReferenceNode.getAttributes().getNamedItem("URI").getNodeValue();
         if (assertionId != null && !assertionId.isEmpty()) {
            assertionId = assertionId.substring(1);
         } else {
            assertionId = assertionReferenceNode.getParentNode().getParentNode().getParentNode().getAttributes().getNamedItem("ID").getNodeValue();
         }

         nameQuery = "/samlp:Response//saml:Assertion[@ID='" + assertionId + "']";
      }

      nameQuery = nameQuery + assertionXpath;
      return this.query(nameQuery, null);
   }

   private void validateResponse() throws Exception {
      Cookie samlCookie = null;

      try {
         String currentUrl = this.request.getQueryString() == null
            ? this.request.getRequestURL().toString()
            : this.request.getRequestURL().append("?").append(this.request.getQueryString()).toString();
         Long currentTimeinMillis = System.currentTimeMillis();
         String requestId = null;
         if (this.samlResponseDocument == null) {
            throw new Exception("SAML Response is not loaded");
         }

         if (currentUrl == null || currentUrl.isEmpty()) {
            throw new Exception("The URL of the current host was not established");
         }

         Element rootElement = this.samlResponseDocument.getDocumentElement();
         rootElement.normalize();
         Cookie[] cookies = this.request.getCookies();
         samlCookie = cookies != null ? Arrays.stream(cookies).filter(requestCookie -> {
            return requestCookie.getName().equals(SAML_TEMP_COOKIE);
         }).findFirst().orElse(null) : null;
         if (samlCookie != null) {
            requestId = samlCookie.getValue();
         }

         String responseInResponseTo = rootElement.hasAttribute("InResponseTo") ? rootElement.getAttribute("InResponseTo") : null;
         if (responseInResponseTo != null && requestId == null) {
            throw new SamlException("The Response has an InResponseTo attribute: " + responseInResponseTo + " while no InResponseTo was expected", 50);
         }

         if (requestId != null && !Objects.equals(responseInResponseTo, requestId)) {
            throw new SamlException(
               "The InResponseTo of the Response: " + responseInResponseTo + ", does not match the ID of the AuthNRequest sent by the SP: " + requestId, 50
            );
         }

         if (!rootElement.getAttribute("Version").equals("2.0")) {
            throw new SamlException("Unsupported SAML Version.", 16);
         }

         if (!rootElement.hasAttribute("ID")) {
            throw new SamlException("Missing ID attribute on SAML Response.", 17);
         }

         NodeList statusElement = this.samlResponseDocument.getElementsByTagNameNS("urn:oasis:names:tc:SAML:2.0:protocol", "StatusCode");
         if (statusElement == null || statusElement.getLength() == 0) {
            throw new SamlException("Missing Status on response", 18);
         }

         NamedNodeMap attributes = statusElement.item(0).getAttributes();
         if (attributes == null || attributes.getLength() == 0) {
            throw new SamlException("Missing Status Code on response", 19);
         }

         Node namedItem = attributes.getNamedItem("Value");
         if (namedItem == null) {
            throw new SamlException("Exception while obtaining saml status", 20);
         }

         if (!namedItem.getNodeValue().equals("urn:oasis:names:tc:SAML:2.0:status:Success")) {
            if (namedItem.getNodeValue().equals("urn:oasis:names:tc:SAML:2.0:status:Responder")) {
               throw new SamlException("Responser failure", 21);
            }

            if (namedItem.getNodeValue().equals("urn:oasis:names:tc:SAML:2.0:status:Requester")) {
               throw new SamlException("Requester failure", 22);
            }

            throw new SamlException("Saml reponse has failed", 23);
         }

         LOGGER.log(Level.FINE, "Got success status code in saml response");
         if (!this.validateNumAssertions()) {
            throw new SamlException("SAML Response must contain only 1 Signed Assertion.", 53);
         }

         Date sessionExpiration = this.getSessionNotOnOrAfter();
         if (sessionExpiration != null) {
            Long sessionExpiryWithClockDrift = sessionExpiration.getTime() + Constants.ALLOWED_CLOCK_DRIFT.intValue();
            if (sessionExpiryWithClockDrift == currentTimeinMillis || sessionExpiryWithClockDrift < currentTimeinMillis) {
               throw new SamlException("The attributes have expired, based on the SessionNotOnOrAfter of the AttributeStatement of this Response", 41);
            }
         }

         if (rootElement.hasAttribute("Destination")) {
            String destinationUrl = rootElement.getAttribute("Destination");
            if (destinationUrl != null && isValidUrl(destinationUrl)) {
               if (destinationUrl.isEmpty()) {
                  throw new SamlException("The response has an empty Destination value", 43);
               }

               if (!new URL(destinationUrl).equals(new URL(currentUrl))) {
                  throw new SamlException("The response was received at " + currentUrl + " instead of " + destinationUrl, 42);
               }
            }
         }

         List<String> audiences = this.getAudienceList();
         if (!audiences.isEmpty() && !audiences.contains(this.settings.getSpEntityId())) {
            throw new SamlException(this.settings.getSpEntityId() + " is not a valid audience for this Response", 52);
         }

         List<String> issuers = this.getIssuers();

         for (int i = 0; i < issuers.size(); i++) {
            String issuer = issuers.get(i);
            if (issuer.isEmpty()) {
               throw new SamlException(String.format("Invalid issuer in the Assertion/Response"), 44);
            }
         }

         if (!this.validateTimestamps(currentTimeinMillis)) {
            throw new Exception("Timing issues (please check your clock settings)");
         }

         ArrayList<String> signedElements = this.processSignedElements();
         String responseTag = "{urn:oasis:names:tc:SAML:2.0:protocol}Response";
         String assertionTag = "{urn:oasis:names:tc:SAML:2.0:assertion}Assertion";
         boolean hasSignedResponse = signedElements.contains(responseTag);
         boolean hasSignedAssertion = signedElements.contains(assertionTag);
         if (signedElements.isEmpty() || !hasSignedAssertion && !hasSignedResponse) {
            throw new SamlException("No Signature found. SAML Response rejected", 35);
         }

         X509Certificate cert = this.settings.getIdpx509cert();
         if (hasSignedResponse && !SamlUtil.validateSign(this.samlResponseDocument, cert, "/samlp:Response/ds:Signature")) {
            throw new SamlException("Signature validation failed. SAML Response rejected", 36);
         }

         Document documentToCheckAssertion = this.samlResponseDocument;
         if (hasSignedAssertion && !SamlUtil.validateSign(documentToCheckAssertion, cert, "/samlp:Response/saml:Assertion/ds:Signature")) {
            throw new SamlException("Signature validation failed. SAML Response rejected", 36);
         }

         sessionIndex = this.getSessionIndexInResponse();
         LOGGER.log(Level.FINE, "SAMLResponse validated --> " + this.samlResponseString);
      } finally {
         if (samlCookie != null) {
            samlCookie.setValue("");
            samlCookie.setMaxAge(0);
            this.response.addCookie(samlCookie);
         }
      }
   }

   private Boolean validateNumAssertions() throws IllegalArgumentException {
      NodeList assertionNodes = this.samlResponseDocument.getElementsByTagNameNS("urn:oasis:names:tc:SAML:2.0:assertion", "Assertion");
      return assertionNodes.getLength() == 1;
   }

   private List<String> getAudienceList() throws XPathExpressionException {
      List<String> audiences = new ArrayList<>();
      NodeList entries = this.queryAssertion("/saml:Conditions/saml:AudienceRestriction/saml:Audience");

      for (int i = 0; i < entries.getLength(); i++) {
         if (entries.item(i) != null) {
            String value = entries.item(i).getTextContent();
            if (value != null) {
               value = value.trim();
            }

            if (!StringUtils.isEmpty(value)) {
               audiences.add(value);
            }
         }
      }

      return audiences;
   }

   private static boolean isValidUrl(String url) {
      try {
         new URL(url).toURI();
         return true;
      } catch (URISyntaxException var2) {
         return false;
      } catch (MalformedURLException var3) {
         return false;
      }
   }

   private boolean validateTimestamps(Long currenTimeInMillis) throws SamlException, DOMException, ParseException {
      NodeList timestampNodes = this.samlResponseDocument.getElementsByTagNameNS("*", "Conditions");
      if (timestampNodes.getLength() != 0) {
         for (int i = 0; i < timestampNodes.getLength(); i++) {
            NamedNodeMap attrName = timestampNodes.item(i).getAttributes();
            Node nbAttribute = attrName.getNamedItem("NotBefore");
            Node naAttribute = attrName.getNamedItem("NotOnOrAfter");
            if (naAttribute != null) {
               Date notOnOrAfterDate = SamlUtil.parseDate(naAttribute.getNodeValue());
               Long notOnOrAfterinMillis = notOnOrAfterDate.getTime() + Constants.ALLOWED_CLOCK_DRIFT.intValue();
               if (notOnOrAfterinMillis <= currenTimeInMillis) {
                  throw new SamlException("Could not validate timestamp: expired. Check system clock.", 47);
               }
            }

            if (nbAttribute != null) {
               Date notBeforeDate = SamlUtil.parseDate(nbAttribute.getNodeValue());
               Long notBeforeinMillis = notBeforeDate.getTime() - Constants.ALLOWED_CLOCK_DRIFT.intValue();
               if (notBeforeinMillis > currenTimeInMillis) {
                  throw new SamlException("Could not validate timestamp: not yet valid. Check system clock.", 46);
               }
            }
         }
      }

      return true;
   }

   private List<String> getIssuers() throws XPathExpressionException, SamlException {
      List<String> issuers = new ArrayList<>();
      NodeList responseIssuer = SamlUtil.query(this.samlResponseDocument, "/samlp:Response/saml:Issuer", null);
      if (responseIssuer.getLength() > 0) {
         if (responseIssuer.getLength() != 1) {
            throw new SamlException("Issuer of the Response is multiple.", 48);
         }

         String value = responseIssuer.item(0).getTextContent();
         if (!issuers.contains(value)) {
            issuers.add(value);
         }
      }

      NodeList assertionIssuer = this.queryAssertion("/saml:Issuer");
      if (assertionIssuer.getLength() == 1) {
         String value = assertionIssuer.item(0).getTextContent();
         if (!issuers.contains(value)) {
            issuers.add(value);
         }

         return issuers;
      } else {
         throw new SamlException("Issuer of the Assertion not found or multiple.", 49);
      }
   }

   private ArrayList<String> processSignedElements() throws XPathExpressionException, SamlException {
      ArrayList<String> signedElements = new ArrayList<>();
      ArrayList<String> verifiedSeis = new ArrayList<>();
      ArrayList<String> verifiedIds = new ArrayList<>();
      NodeList signNodes = this.query("//ds:Signature", null);

      for (int i = 0; i < signNodes.getLength(); i++) {
         Node signNode = signNodes.item(i);
         String signedElement = "{" + signNode.getParentNode().getNamespaceURI() + "}" + signNode.getParentNode().getLocalName();
         String responseTag = "{urn:oasis:names:tc:SAML:2.0:protocol}Response";
         String assertionTag = "{urn:oasis:names:tc:SAML:2.0:assertion}Assertion";
         if (!signedElement.equals(responseTag) && !signedElement.equals(assertionTag)) {
            throw new SamlException("Invalid Signature Element " + signedElement + " SAML Response rejected", 24);
         }

         Node idNode = signNode.getParentNode().getAttributes().getNamedItem("ID");
         if (idNode == null || idNode.getNodeValue() == null || idNode.getNodeValue().isEmpty()) {
            throw new SamlException("Signed Element must contain an ID. SAML Response rejected", 25);
         }

         String idValue = idNode.getNodeValue();
         if (verifiedIds.contains(idValue)) {
            throw new SamlException("Duplicated ID. SAML Response rejected", 26);
         }

         verifiedIds.add(idValue);
         NodeList refNodes = SamlUtil.query(null, "ds:SignedInfo/ds:Reference", signNode);
         if (refNodes.getLength() != 1) {
            throw new SamlException("Unexpected number of Reference nodes found for signature. SAML Response rejected.", 30);
         }

         Node refNode = refNodes.item(0);
         Node seiNode = refNode.getAttributes().getNamedItem("URI");
         if (seiNode != null && seiNode.getNodeValue() != null && !seiNode.getNodeValue().isEmpty()) {
            String sei = seiNode.getNodeValue().substring(1);
            if (!sei.equals(idValue)) {
               throw new SamlException("Found an invalid Signed Element. SAML Response rejected", 27);
            }

            if (verifiedSeis.contains(sei)) {
               throw new SamlException("Duplicated Reference URI. SAML Response rejected", 28);
            }

            verifiedSeis.add(sei);
         }

         signedElements.add(signedElement);
      }

      if (!signedElements.isEmpty() && !this.validateSignedElements(signedElements)) {
         throw new SamlException("Found an unexpected Signature Element. SAML Response rejected", 29);
      } else {
         return signedElements;
      }
   }

   private boolean validateSignedElements(ArrayList<String> signedElements) throws XPathExpressionException, SamlException {
      if (signedElements.size() > 2) {
         return false;
      } else {
         Map<String, Integer> occurrences = new HashMap<>();

         for (String e : signedElements) {
            if (occurrences.containsKey(e)) {
               occurrences.put(e, occurrences.get(e) + 1);
            } else {
               occurrences.put(e, 1);
            }
         }

         String responseTag = "{urn:oasis:names:tc:SAML:2.0:protocol}Response";
         String assertionTag = "{urn:oasis:names:tc:SAML:2.0:assertion}Assertion";
         if ((!occurrences.containsKey(responseTag) || occurrences.get(responseTag) <= 1)
            && (!occurrences.containsKey(assertionTag) || occurrences.get(assertionTag) <= 1)
            && (occurrences.containsKey(responseTag) || occurrences.containsKey(assertionTag))) {
            if (occurrences.containsKey(responseTag)) {
               NodeList expectedSignatureNode = this.query("/samlp:Response/ds:Signature", null);
               if (expectedSignatureNode.getLength() != 1) {
                  throw new SamlException("Unexpected number of Response signatures found. SAML Response rejected.", 31);
               }
            }

            if (occurrences.containsKey(assertionTag)) {
               NodeList expectedSignatureNode = this.query("/samlp:Response/saml:Assertion/ds:Signature", null);
               if (expectedSignatureNode.getLength() != 1) {
                  throw new SamlException("Unexpected number of Assertion signatures found. SAML Response rejected.", 32);
               }
            }

            return true;
         } else {
            return false;
         }
      }
   }

   private NodeList query(String nameQuery, Node context) throws XPathExpressionException {
      return SamlUtil.query(this.samlResponseDocument, nameQuery, context);
   }

   private void loadXmlFromBase64(String responseStr) throws SamlException, ParserConfigurationException, XPathExpressionException, SAXException, IOException {
      this.samlResponseString = new String(SamlUtil.base64decoder(responseStr), "UTF-8");
      this.samlResponseDocument = SamlUtil.loadXML(this.samlResponseString);
      if (this.samlResponseDocument == null) {
         throw new SamlException("SAML Response could not be processed", 13);
      }
   }

   /** @deprecated */
   public void logout() throws IOException {
      this.logout(null);
   }

   public void logout(HttpServletRequest request) throws IOException {
      LogoutRequest logoutRequest = new LogoutRequest(this.settings, request);
      request.getSession().setAttribute("AuthID", logoutRequest.getID());
      if (this.settings.getIdpSingleLogoutServiceUrl() == null) {
         throw new RuntimeException("Logout URL of IDP is not configured.");
      } else {
         if (this.settings.getIdpSingleLogoutServiceBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")) {
            this.sendPostRequestToIDP(this.settings.getIdpSingleLogoutServiceUrl().toString(), logoutRequest.getEncodedLogoutRequest());
         } else {
            Map<String, String> parameters = new HashMap<>();
            String samlLogoutRequest = logoutRequest.getEncodedLogoutRequest();
            parameters.put("SAMLRequest", samlLogoutRequest);
            if (this.settings.getLogoutRequestSigned()) {
               String sigAlg = this.settings.getSignatureAlgorithm();
               String signature = this.buildSignature(samlLogoutRequest, sigAlg, "SAMLRequest");
               parameters.put("SigAlg", sigAlg);
               parameters.put("Signature", signature);
            }

            SamlUtil.sendRedirect(this.response, this.settings.getIdpSingleLogoutServiceUrl().toString(), parameters);
            LOGGER.log(Level.FINE, "Logout request params :: {0}", parameters);
         }
      }
   }

   public void processSLO() throws Exception {
      String samlRequestParameter = this.request.getParameter("SAMLRequest");
      String samlResponseParameter = this.request.getParameter("SAMLResponse");
      if (samlResponseParameter != null) {
         LogoutResponse logoutResponse = new LogoutResponse(this.settings, this.request);
         if (!logoutResponse.isValid()) {
            LOGGER.log(Level.SEVERE, "processSLO error. invalid_logout_response");
            LOGGER.log(Level.FINE, " --> " + samlResponseParameter);
            throw new SamlException("Exception occurred while validating IDP initiated logout request", 10);
         }

         String status = logoutResponse.getStatus();
         if (status != null && status.equals("urn:oasis:names:tc:SAML:2.0:status:Success")) {
            LOGGER.log(Level.FINE, "processSLO success --> " + samlResponseParameter);
            this.request.getSession().invalidate();
         } else {
            LOGGER.log(Level.SEVERE, "processSLO error. logout_not_success");
            LOGGER.log(Level.FINE, " --> " + samlResponseParameter);
         }
      } else {
         if (samlRequestParameter == null) {
            String errorMsg = "SAML LogoutRequest/LogoutResponse not found.";
            LOGGER.log(Level.SEVERE, "processSLO error." + errorMsg);
            throw new SamlException(errorMsg, 9);
         }

         LogoutRequest logoutRequest = new LogoutRequest(this.settings, this.request);
         if (!logoutRequest.isValid()) {
            LOGGER.log(Level.SEVERE, "processSLO error. invalid_logout_request");
            LOGGER.log(Level.FINE, " --> " + samlRequestParameter);
         } else {
            LOGGER.log(Level.FINE, "processSLO success --> " + samlRequestParameter);
            this.request.getSession().invalidate();
            LogoutResponse logoutResponseBuilder = new LogoutResponse(this.settings, this.request);
            logoutResponseBuilder.build(logoutRequest.getID());
            if (this.settings.getIdpSingleLogoutServiceBinding().equals("urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST")) {
               this.sendPostRequestToIDP(this.settings.getIdpSingleLogoutServiceResponseUrl().toString(), logoutResponseBuilder.getEncodedLogoutResponse());
            } else {
               Map<String, String> parameters = new HashMap<>();
               String samlLogoutResponse = logoutResponseBuilder.getEncodedLogoutResponse();
               parameters.put("SAMLResponse", samlLogoutResponse);
               if (this.settings.getLogoutResponseSigned()) {
                  String sigAlg = this.settings.getSignatureAlgorithm();
                  String signature = this.buildSignature(samlLogoutResponse, sigAlg, "SAMLResponse");
                  parameters.put("SigAlg", sigAlg);
                  parameters.put("Signature", signature);
               }

               SamlUtil.sendRedirect(this.response, this.settings.getIdpSingleLogoutServiceUrl().toString(), parameters);
               LOGGER.log(Level.FINE, "Logout request params :: {0}", parameters);
            }
         }
      }
   }

   private void sendPostRequestToIDP(String sloUrl, String samlString) throws IOException {
      this.response.reset();
      this.response.setContentType("text/html; charset=utf-8");
      StringBuilder sb = new StringBuilder();
      sb.append("<html>");
      sb.append("<body onload='document.forms[\"form\"].submit()'>");
      sb.append("<form name='form' action='" + sloUrl + "' method='post'>");
      sb.append("<input type='hidden' name='SAMLRequest' value='" + IAMEncoder.encodeHTMLAttribute(samlString) + "'>");
      sb.append("</form>");
      sb.append("</body>");
      sb.append("</html>");
      LOGGER.log(Level.FINE, "sending post request to logout from IDP :: " + sb.toString());
      PrintWriter pw = this.response.getWriter();
      pw.write(sb.toString());
      pw.flush();
      pw.close();
   }

   public SamlSettings getSettings() {
      return this.settings;
   }

   private String getSessionIndexInResponse() throws XPathExpressionException {
      String sessionIndex = null;
      NodeList entries = this.queryAssertion("/saml:AuthnStatement[@SessionIndex]");
      if (entries.getLength() > 0) {
         sessionIndex = entries.item(0).getAttributes().getNamedItem("SessionIndex").getNodeValue();
      }

      return sessionIndex;
   }

   static {
      StringBuilder template = new StringBuilder();
      template.append(
         "<samlp:AuthnRequest \n xmlns:samlp=\"urn:oasis:names:tc:SAML:2.0:protocol\" \n xmlns:saml=\"urn:oasis:names:tc:SAML:2.0:assertion\" \n ID=\"{id}\" \n Version=\"2.0\" \n IssueInstant=\"{issueInstant}\" \n ProviderName=\"ME\" \n IsPassive=\"false\" \n {destinationStr} \n ProtocolBinding=\"urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST\" \n AssertionConsumerServiceURL=\"{assertionConsumerServiceURL}\">"
      );
      template.append("\n \t<saml:Issuer>{spEntityid}</saml:Issuer>");
      template.append("\n \t{nameIDPolicyStr}\n \t</samlp:AuthnRequest>");
      authRequestTemplate = template.toString();
   }
}
