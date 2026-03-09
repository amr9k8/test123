package com.adventnet.authentication.saml.util;

import com.adventnet.authentication.saml.SamlAuthHandler;
import com.adventnet.authentication.saml.SamlException;
import com.adventnet.authentication.saml.settings.SamlSettings;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.zoho.mickey.bean.BeanHelper;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringWriter;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.KeyFactory;
import java.security.NoSuchAlgorithmException;
import java.security.NoSuchProviderException;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.SignatureException;
import java.security.cert.Certificate;
import java.security.cert.CertificateEncodingException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TimeZone;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.xml.namespace.NamespaceContext;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpression;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.fileupload.FileItem;
import org.apache.commons.fileupload.FileUploadException;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.commons.fileupload.servlet.ServletFileUpload;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.xml.security.Init;
import org.apache.xml.security.exceptions.XMLSecurityException;
import org.apache.xml.security.signature.XMLSignature;
import org.apache.xml.security.transforms.Transforms;
import org.apache.xml.security.utils.XMLUtils;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class SamlUtil {
   private static final Logger LOGGER = Logger.getLogger(SamlUtil.class.getName());
   public static final String RESPONSE_SIGNATURE_XPATH = "/samlp:Response/ds:Signature";
   public static final String ASSERTION_SIGNATURE_XPATH = "/samlp:Response/saml:Assertion/ds:Signature";
   public static final String LOGOUT_REQUEST_SIGNATURE_XPATH = "/samlp:LogoutRequest/ds:Signature";
   public static final String LOGOUT_RESPONSE_SIGNATURE_XPATH = "/samlp:LogoutResponse/ds:Signature";
   private static final String SAML_DATE_FORMAT = "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'";
   private static final String SAML20_DATE_FORMAT = "yyyy-MM-dd'T'HH:mm:ss'Z'";
   private static SamlSettings samlSettings = null;
   public static final String SAMLREQUEST = "SAMLRequest";
   public static final String SAMLRESPONSE = "SAMLResponse";
   public static final String SAML_LOGOUT_REQUEST = "SAMLLogoutRequest";
   public static final String SAML_LOGOUT_RESPONSE = "SAMLLogoutRequest";
   private static SamlAuthHandler samlAuthHandler;

   public static PrivateKey loadPrivateKey(String keyString) throws GeneralSecurityException {
      Init.init();
      keyString = formatPrivateKey(keyString);
      KeyFactory kf = KeyFactory.getInstance("RSA");
      byte[] encoded = Base64.decodeBase64(keyString);
      PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(encoded);
      return kf.generatePrivate(keySpec);
   }

   private static String formatPrivateKey(String key) {
      String xKey = "";
      if (key != null) {
         xKey = key.replace("\\x0D", "").replace("\r", "").replace("\\x0A", "").replace("\n", "").replace(" ", "");
         if (!xKey.isEmpty()) {
            if (xKey.startsWith("-----BEGINPRIVATEKEY-----")) {
               xKey = xKey.replace("-----BEGINPRIVATEKEY-----", "").replace("-----ENDPRIVATEKEY-----", "");
            } else {
               xKey = xKey.replace("-----BEGINRSAPRIVATEKEY-----", "").replace("-----ENDRSAPRIVATEKEY-----", "");
            }
         }
      }

      return xKey;
   }

   public static X509Certificate loadCert(String certString) throws CertificateException {
      LOGGER.log(Level.FINE, "certSring before formatting :: " + certString);
      certString = formatCert(certString);
      LOGGER.log(Level.FINE, "certSring after formatting :: " + certString);
      return (X509Certificate)CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(toBytesUtf8(certString)));
   }

   private static String formatCert(String cert) {
      String x509cert = "";
      if (cert != null) {
         x509cert = cert.replace("\\x0D", "").replace("\r", "").replace("\\x0A", "").replace("\n", "").replace(" ", "");
         if (!x509cert.isEmpty()) {
            x509cert = x509cert.replace("-----BEGINCERTIFICATE-----", "").replace("-----ENDCERTIFICATE-----", "");
            x509cert = "-----BEGIN CERTIFICATE-----\n\r" + x509cert + "\n\r-----END CERTIFICATE-----";
         }
      }

      return x509cert;
   }

   public static String generateUniqueID() {
      return "ME_" + UUID.randomUUID();
   }

   public static String deflatedBase64encoded(String input) throws IOException {
      ByteArrayOutputStream bytesOut = new ByteArrayOutputStream();
      Deflater deflater = new Deflater(8, true);
      DeflaterOutputStream deflaterStream = new DeflaterOutputStream(bytesOut, deflater);
      deflaterStream.write(input.getBytes(Charset.forName("UTF-8")));
      deflaterStream.finish();
      return new String(Base64.encodeBase64(bytesOut.toByteArray()));
   }

   public static String base64encoder(byte[] input) {
      return toStringUtf8(Base64.encodeBase64(input));
   }

   public static String base64encoder(String input) {
      return base64encoder(toBytesUtf8(input));
   }

   public static String urlEncoder(String input) {
      if (input != null) {
         try {
            return URLEncoder.encode(input, "UTF-8");
         } catch (UnsupportedEncodingException var2) {
            LOGGER.log(Level.SEVERE, "URL encoder error :: ", (Throwable)var2);
            throw new IllegalArgumentException(var2);
         }
      } else {
         return null;
      }
   }

   private static String signatureAlgConversion(String sign) {
      String convertedSignatureAlg = "";
      if (sign == null) {
         convertedSignatureAlg = "SHA1withRSA";
      } else if (sign.equals("http://www.w3.org/2000/09/xmldsig#dsa-sha1")) {
         convertedSignatureAlg = "SHA1withDSA";
      } else if (sign.equals("http://www.w3.org/2001/04/xmldsig-more#rsa-sha256")) {
         convertedSignatureAlg = "SHA256withRSA";
      } else if (sign.equals("http://www.w3.org/2001/04/xmldsig-more#rsa-sha384")) {
         convertedSignatureAlg = "SHA384withRSA";
      } else if (sign.equals("http://www.w3.org/2001/04/xmldsig-more#rsa-sha512")) {
         convertedSignatureAlg = "SHA512withRSA";
      } else {
         convertedSignatureAlg = "SHA1withRSA";
      }

      return convertedSignatureAlg;
   }

   public static void sendRedirect(HttpServletResponse response, String location, Map<String, String> parameters) throws IOException {
      String target = location;
      if (!parameters.isEmpty()) {
         boolean first = !location.contains("?");

         for (Entry<String, String> parameter : parameters.entrySet()) {
            if (first) {
               target = target + "?";
               first = false;
            } else {
               target = target + "&";
            }

            target = target + parameter.getKey();
            if (!parameter.getValue().isEmpty()) {
               target = target + "=" + urlEncoder(parameter.getValue());
            }
         }
      }

      response.sendRedirect(target);
   }

   public static byte[] base64decoder(String input) {
      return Base64.decodeBase64(toBytesUtf8(input));
   }

   private static byte[] toBytesUtf8(String str) {
      try {
         return str.getBytes("UTF-8");
      } catch (UnsupportedEncodingException var2) {
         throw new IllegalStateException(var2);
      }
   }

   public static Document loadXML(String xml) {
      try {
         if (xml.contains("<!ENTITY")) {
            throw new Exception("Detected use of ENTITY in XML, disabled to prevent XXE/XEE attacks");
         } else {
            return convertStringToDocument(xml);
         }
      } catch (Exception var2) {
         LOGGER.log(Level.FINE, "Load XML error: " + var2.getMessage(), (Throwable)var2);
         return null;
      }
   }

   public static Document convertStringToDocument(String samlString) {
      try {
         Properties dbfFeatures = new Properties();
         dbfFeatures.put("http://xml.org/sax/features/external-general-entities", false);
         dbfFeatures.put("http://xml.org/sax/features/external-parameter-entities", false);
         dbfFeatures.put("http://xml.org/sax/features/namespaces", true);
         dbfFeatures.put("http://apache.org/xml/features/include-comments", false);
         DocumentBuilder samlDocument = SecurityUtil.createDocumentBuilder(false, false, dbfFeatures);
         Document doc = samlDocument.parse(new ByteArrayInputStream(samlString.getBytes()));
         XPath xpath = XPathFactory.newInstance().newXPath();
         XPathExpression expr = xpath.compile("//*[@ID]");
         NodeList nodeList = (NodeList)expr.evaluate(doc, XPathConstants.NODESET);

         for (int i = 0; i < nodeList.getLength(); i++) {
            Element elem = (Element)nodeList.item(i);
            Attr attr = (Attr)elem.getAttributes().getNamedItem("ID");
            elem.setIdAttributeNode(attr, true);
         }

         return doc;
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred while converting string to document", (Throwable)var10);
         throw new RuntimeException("Exception occurred while converting string to document :: " + var10.getMessage());
      }
   }

   public static String convertDocumentToString(Document doc) {
      Init.init();
      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      XMLUtils.outputDOM(doc, baos);
      return toStringUtf8(baos.toByteArray());
   }

   private static String toStringUtf8(byte[] byteArray) {
      try {
         return new String(byteArray, "UTF-8");
      } catch (UnsupportedEncodingException var2) {
         throw new IllegalStateException(var2);
      }
   }

   public static NodeList query(Document dom, String query, Node context) throws XPathExpressionException {
      XPath xpath = XPathFactory.newInstance().newXPath();
      xpath.setNamespaceContext(new NamespaceContext() {
         @Override
         public String getNamespaceURI(String prefix) {
            String result = null;
            if (prefix.equals("samlp") || prefix.equals("samlp2")) {
               result = "urn:oasis:names:tc:SAML:2.0:protocol";
            } else if (prefix.equals("saml") || prefix.equals("saml2")) {
               result = "urn:oasis:names:tc:SAML:2.0:assertion";
            } else if (prefix.equals("ds")) {
               result = "http://www.w3.org/2000/09/xmldsig#";
            } else if (prefix.equals("xenc")) {
               result = "http://www.w3.org/2001/04/xmlenc#";
            } else if (prefix.equals("md")) {
               result = "urn:oasis:names:tc:SAML:2.0:metadata";
            }

            return result;
         }

         @Override
         public String getPrefix(String namespaceURI) {
            return null;
         }

         @Override
         public Iterator getPrefixes(String namespaceURI) {
            return null;
         }
      });
      NodeList nodeList;
      if (context == null) {
         nodeList = (NodeList)xpath.evaluate(query, dom, XPathConstants.NODESET);
      } else {
         nodeList = (NodeList)xpath.evaluate(query, context, XPathConstants.NODESET);
      }

      return nodeList;
   }

   public static boolean validateSign(Document doc, X509Certificate cert, String xpath) {
      try {
         NodeList signatures = query(doc, xpath, null);
         return signatures.getLength() == 1 && validateSignNode(signatures.item(0), cert);
      } catch (XPathExpressionException var4) {
         LOGGER.log(Level.WARNING, "Failed to find signature nodes", (Throwable)var4);
         return false;
      }
   }

   private static Boolean validateSignNode(Node signNode, X509Certificate cert) {
      Boolean res = false;

      try {
         Init.init();
         Element sigElement = (Element)signNode;
         XMLSignature signature = new XMLSignature(sigElement, "", true);
         if (cert != null) {
            res = signature.checkSignatureValue(cert);
         }
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, "Error executing validateSignNode: " + var5.getMessage(), (Throwable)var5);
      }

      return res;
   }

   public static Date parseDate(String source) throws ParseException {
      try {
         SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
         sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
         return sdf.parse(source);
      } catch (ParseException var3) {
         SimpleDateFormat sdfx = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
         sdfx.setTimeZone(TimeZone.getTimeZone("UTC"));
         return sdfx.parse(source);
      }
   }

   public static String base64decodedInflated(String input) {
      if (input.isEmpty()) {
         return input;
      } else {
         byte[] decoded = Base64.decodeBase64(input);

         try {
            Inflater decompresser = new Inflater(true);
            decompresser.setInput(decoded);
            byte[] result = new byte[1024];
            String inflated = "";

            while (!decompresser.finished()) {
               int resultLength = decompresser.inflate(result);
               inflated = inflated + new String(result, 0, resultLength, "UTF-8");
            }

            decompresser.end();
            return inflated;
         } catch (Exception var6) {
            return new String(decoded);
         }
      }
   }

   public static Boolean validateBinarySignature(String signedQuery, byte[] signature, X509Certificate cert, String signAlg) throws NoSuchAlgorithmException, NoSuchProviderException, InvalidKeyException, SignatureException {
      Boolean valid = false;

      try {
         Init.init();
         String convertedSigAlg = signatureAlgConversion(signAlg);
         Signature sig = Signature.getInstance(convertedSigAlg);
         sig.initVerify(cert.getPublicKey());
         sig.update(signedQuery.getBytes());
         valid = sig.verify(signature);
      } catch (Exception var7) {
         LOGGER.log(Level.WARNING, "Error executing validateSign: " + var7.getMessage(), (Throwable)var7);
      }

      return valid;
   }

   public static String formatDateTime(long timeInMillis) {
      Date date = new Date(timeInMillis);
      SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'");
      sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
      return sdf.format(date);
   }

   public static String addSign(Document document, PrivateKey key, X509Certificate certificate, String signAlgorithm) throws XMLSecurityException, XPathExpressionException {
      Init.init();
      if (document == null) {
         throw new IllegalArgumentException("Provided document was null");
      } else if (document.getDocumentElement() == null) {
         throw new IllegalArgumentException("The Xml Document has no root element.");
      } else if (key == null) {
         throw new IllegalArgumentException("Provided key was null");
      } else if (certificate == null) {
         throw new IllegalArgumentException("Provided certificate was null");
      } else {
         if (signAlgorithm == null || signAlgorithm.isEmpty()) {
            signAlgorithm = "http://www.w3.org/2000/09/xmldsig#rsa-sha1";
         }

         String c14nMethod = "http://www.w3.org/2001/10/xml-exc-c14n#";
         XMLSignature sig = new XMLSignature(document, null, signAlgorithm, c14nMethod);
         Element root = document.getDocumentElement();
         document.setXmlStandalone(false);
         NodeList issuerNodes = query(document, "//saml:Issuer", null);
         if (issuerNodes.getLength() > 0) {
            Node issuer = issuerNodes.item(0);
            root.insertBefore(sig.getElement(), issuer.getNextSibling());
         } else {
            root.insertBefore(sig.getElement(), root.getFirstChild());
         }

         String id = root.getAttribute("ID");
         String reference = id;
         if (!id.isEmpty()) {
            root.setIdAttributeNS(null, "ID", true);
            reference = "#" + id;
         }

         Transforms transforms = new Transforms(document);
         transforms.addTransform("http://www.w3.org/2000/09/xmldsig#enveloped-signature");
         transforms.addTransform(c14nMethod);
         sig.addDocument(reference, transforms, "http://www.w3.org/2000/09/xmldsig#sha1");
         sig.addKeyInfo(certificate);
         sig.sign(key);
         return convertDocumentToString(document);
      }
   }

   public static void loadSamlProperties() throws Exception {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("SAMLIDP"));
      sq.addSelectColumn(Column.getColumn("SAMLIDP", "*"));
      sq.setCriteria(new Criteria(new Column("SAMLIDP", "ENABLED"), true, 0));
      DataObject dob = BeanHelper.getCachedPersistenceBean().get(sq);
      if (dob.isEmpty()) {
         throw new Exception("No IDP is enabled");
      } else {
         sq = new SelectQueryImpl(Table.getTable("SAMLSP"));
         sq.addSelectColumn(Column.getColumn("SAMLSP", "*"));
         DataObject dobj = BeanHelper.getCachedPersistenceBean().get(sq);
         if (dob.isEmpty()) {
            throw new Exception("SP settings are not available");
         } else {
            DataObject data = new WritableDataObject();
            data.addRow(dobj.getFirstRow("SAMLSP"));
            data.addRow(dob.getFirstRow("SAMLIDP"));
            samlSettings = getSAMLSettings(data);
         }
      }
   }

   public static Properties getIDPSettings(DataObject dob) throws Exception {
      if (dob.isEmpty()) {
         throw new Exception("No IDP is enabled ");
      } else {
         Properties props = new Properties();
         Row idpRow = dob.getFirstRow("SAMLIDP");
         props.setProperty("saml.idp.x509cert", (String)idpRow.get("CERTIFICATE"));
         props.setProperty("saml.idp.single_logout_service.url", (String)(idpRow.get("SLO_URL") != null ? idpRow.get("SLO_URL") : ""));
         props.setProperty("saml.idp.single_sign_on_service.url", (String)idpRow.get("SSO_URL"));
         props.setProperty(
            "saml.idp.single_logout_service.response.url", (String)(idpRow.get("SLO_RESPONSE_URL") != null ? idpRow.get("SLO_RESPONSE_URL") : "")
         );
         props.setProperty("saml.security.signature_algorithm", (String)idpRow.get("ALGORITHM"));
         props.setProperty("saml.security.logoutresponse_signed", Boolean.toString((Boolean)idpRow.get("SIGNED")));
         props.setProperty("saml.security.logoutrequest_signed", Boolean.toString((Boolean)idpRow.get("SIGNED")));
         props.setProperty("saml.security.validate_signed_logoutrequest", Boolean.toString((Boolean)idpRow.get("VALIDATE_SIGNATURE")));
         props.setProperty("saml.security.validate_signed_logoutresponse", Boolean.toString((Boolean)idpRow.get("VALIDATE_SIGNATURE")));
         props.setProperty("saml.idp.nameidformat", (String)idpRow.get("NAME_ID_FORMAT"));
         if (idpRow.get("NAME_ID") != null) {
            props.setProperty("saml.idp.nameid", (String)idpRow.get("NAME_ID"));
         }

         String binding = (String)idpRow.get("BINDING");
         if (!binding.equalsIgnoreCase("post") && !binding.equalsIgnoreCase("redirect")) {
            throw new Exception("http post and redirect binding alone are supported!!");
         } else {
            String bindingProperty = binding.equals("POST")
               ? "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-POST"
               : "urn:oasis:names:tc:SAML:2.0:bindings:HTTP-Redirect";
            props.setProperty("saml.idp.single_sign_on_service.binding", bindingProperty);
            props.setProperty("saml.idp.single_logout_service.binding", bindingProperty);
            LOGGER.log(Level.FINE, "idp props in util :: " + props);
            return props;
         }
      }
   }

   public static Properties getSPSettings(DataObject dob) throws Exception {
      if (dob.isEmpty()) {
         throw new Exception("SP settings are not available");
      } else {
         Properties props = new Properties();
         Row spRow = dob.getFirstRow("SAMLSP");
         props.setProperty("saml.sp.entityid", (String)spRow.get("ENTITY_ID"));
         props.setProperty("saml.sp.assertion_consumer_service.url", (String)spRow.get("ACS_URL"));
         if (spRow.get("CERTIFICATE") != null) {
            props.setProperty("saml.sp.x509cert", (String)spRow.get("CERTIFICATE"));
         }

         if (spRow.get("PRIVATE_KEY") != null) {
            props.setProperty("saml.sp.privatekey", (String)spRow.get("PRIVATE_KEY"));
         }

         if (spRow.get("SLS_URL") != null) {
            props.setProperty("saml.sp.single_logout_service.url", (String)spRow.get("SLS_URL"));
         }

         props.setProperty("saml.security.authnrequest_signed", Boolean.toString((Boolean)spRow.get("AUTH_REQUEST_SIGNED")));
         return props;
      }
   }

   public static SamlSettings getSAMLSettings(DataObject samlDobj) throws Exception {
      Properties samlProps = new Properties();
      samlProps.putAll(getIDPSettings(samlDobj));
      samlProps.putAll(getSPSettings(samlDobj));
      return new SamlSettings(samlProps);
   }

   public static void addIDP(HttpServletRequest request) throws Exception {
      Row idpRow = new Row("SAMLIDP");
      Map<String, List<FileItem>> map = new HashMap<>();
      fillRow(request, false, idpRow, map);
      DataObject dob = DataAccess.constructDataObject();
      dob.addRow(idpRow);
      BeanHelper.getPersistenceBean().add(dob);
   }

   public static void updateIDP(HttpServletRequest request) throws Exception {
      new HashMap();
      Map<String, List<FileItem>> map = getFormDataInMap(request);
      Row idpRow = new Row("SAMLIDP");
      idpRow.set("ID", ((FileItem)((List)map.get("ID")).get(0)).getString());
      DataObject dob = BeanHelper.getPersistenceBean().get("SAMLIDP", idpRow);
      idpRow = dob.getFirstRow("SAMLIDP");
      fillRow(request, true, idpRow, map);
      dob.updateRow(idpRow);
      BeanHelper.getPersistenceBean().update(dob);
      if ((Boolean)idpRow.get("ENABLED")) {
         loadSamlProperties();
      }
   }

   private static Map<String, List<FileItem>> getFormDataInMap(HttpServletRequest request) throws FileUploadException {
      DiskFileItemFactory dfi = new DiskFileItemFactory();
      dfi.setSizeThreshold(10000000);
      ServletFileUpload sfu = new ServletFileUpload(dfi);
      return sfu.parseParameterMap(request);
   }

   private static void fillRow(HttpServletRequest request, boolean update, Row idpRow, Map<String, List<FileItem>> map) throws Exception {
      InputStream certFileContents = null;
      new ByteArrayOutputStream();
      boolean isValidCert = false;
      if (!ServletFileUpload.isMultipartContent(request)) {
         throw new ServletException("Content type is not multipart/form-data");
      } else {
         List<String> idpKeys = new ArrayList<>();
         idpKeys.add("ALGORITHM");
         idpKeys.add("SLO_RESPONSE_URL");
         idpKeys.add("SLO_URL");
         idpKeys.add("SSO_URL");
         idpKeys.add("ID");
         idpKeys.add("SIGNED");
         idpKeys.add("VALIDATE_SIGNATURE");
         String certificateKey = null;
         if (update) {
            certificateKey = "CERTIFICATE_UPD";
         } else {
            certificateKey = "CERTIFICATE";
            map = getFormDataInMap(request);
         }

         idpKeys.add(certificateKey);

         for (String key : idpKeys) {
            if (map.get(key) != null) {
               if (key.equals(certificateKey)) {
                  certFileContents = map.get(key).get(0).getInputStream();
                  if (certFileContents == null) {
                     throw new ServletException("Exception while validating certificate");
                  }

                  int available = certFileContents.available();
                  if (available > 0) {
                     byte[] b = new byte[available];
                     certFileContents.read(b);
                     ByteArrayInputStream bis = new ByteArrayInputStream(b);
                     isValidCert = false;

                     try {
                        bis.mark(bis.available());
                        isValidCert = isValidCertificate(bis);
                        if (!isValidCert) {
                           throw new ServletException("certificate uploaded is invalid");
                        }

                        bis.reset();
                        ByteArrayOutputStream result = new ByteArrayOutputStream();
                        IOUtils.copy(bis, result);
                        String certificate = result.toString("UTF-8");
                        if (!certificate.contains("BEGIN CERTIFICATE")) {
                           bis.reset();
                           certificate = ConvertDER_to_PEM(bis);
                        }

                        idpRow.set("CERTIFICATE", certificate);
                     } finally {
                        if (certFileContents != null) {
                           certFileContents.close();
                           bis.close();
                        }
                     }
                  }
               } else {
                  idpRow.set(key, map.get(key).get(0).getString());
                  if (key.equalsIgnoreCase("SSO_URL")) {
                     URI uri = new URI((String)idpRow.get("SSO_URL"));
                     idpRow.set("DOMAIN", uri.getHost());
                  }
               }
            }
         }
      }
   }

   private static boolean isValidCertificate(InputStream is) {
      try {
         CertificateFactory cf = CertificateFactory.getInstance("X.509");
         cf.generateCertificate(is);
         return true;
      } catch (Exception var2) {
         var2.printStackTrace();
         return false;
      }
   }

   public static void deleteIDPdata(String[] ids) throws Exception {
      deleteIDP(ids);
   }

   public static void deleteIDPdata(Long[] ids) throws Exception {
      deleteIDP(ids);
   }

   private static void deleteIDP(Object[] ids) throws Exception {
      Criteria allCr = null;

      for (int i = 0; i < ids.length; i++) {
         Criteria cr = new Criteria(new Column("SAMLIDP", "ID"), ids[i], 0);
         allCr = allCr == null ? cr : allCr.or(cr);
         allCr = allCr.and(new Criteria(new Column("SAMLIDP", "ENABLED"), true, 0));
      }

      DataObject dob = BeanHelper.getCachedPersistenceBean().get("SAMLIDP", allCr);
      if (!dob.isEmpty()) {
         throw new Exception("Currently enabled IDENTITY PROVIDER properties cannot be deleted");
      } else {
         allCr = null;

         for (int i = 0; i < ids.length; i++) {
            Criteria cr = new Criteria(new Column("SAMLIDP", "ID"), ids[i], 0);
            allCr = allCr == null ? cr : allCr.or(cr);
         }

         BeanHelper.getPersistenceBean().delete(allCr);
      }
   }

   public static SamlSettings getSamlSettings() throws Exception {
      if (samlSettings != null && samlSettings.arePropsLoaded()) {
         return samlSettings;
      } else {
         loadSamlProperties();
         return samlSettings;
      }
   }

   public static void enableIDP(HttpServletRequest request) throws Exception {
      DataObject dob = BeanHelper.getPersistenceBean().get("SAMLIDP", (Criteria)null);
      dob.set("SAMLIDP", "ENABLED", false);
      Row row = dob.getRow("SAMLIDP", new Criteria(new Column("SAMLIDP", "ID"), Long.valueOf(request.getParameter("ID")), 0));
      row.set("ENABLED", true);
      dob.updateRow(row);
      BeanHelper.getPersistenceBean().update(dob);
      dob = BeanHelper.getPersistenceBean().get("AUTHCONFIG", (Criteria)null);
      dob.set("AUTHCONFIG", "AUTH_MODE", "SAML");
      BeanHelper.getPersistenceBean().update(dob);
      loadSamlProperties();
   }

   public static void disableSAML(HttpServletRequest request) throws Exception {
      DataObject dob = BeanHelper.getPersistenceBean().get("SAMLIDP", (Criteria)null);
      dob.set("SAMLIDP", "ENABLED", false);
      BeanHelper.getPersistenceBean().update(dob);
      dob = BeanHelper.getPersistenceBean().get("AUTHCONFIG", (Criteria)null);
      dob.set("AUTHCONFIG", "AUTH_MODE", "GENERAL");
      BeanHelper.getPersistenceBean().update(dob);
      request.getSession(false).setAttribute("saml", "false");
   }

   public static boolean isSamlEnabled() throws Exception {
      DataObject dob = BeanHelper.getCachedPersistenceBean().get("AUTHCONFIG", (Criteria)null);
      return !dob.isEmpty() && ((String)dob.getFirstValue("AUTHCONFIG", "AUTH_MODE")).equals("SAML");
   }

   private static String ConvertDER_to_PEM(ByteArrayInputStream bis) throws Exception {
      bis.mark(bis.available());
      CertificateFactory cf = CertificateFactory.getInstance("X.509");
      Certificate c = cf.generateCertificate(bis);
      StringWriter sw = new StringWriter();

      try {
         sw.write("-----BEGIN CERTIFICATE-----\n");
         sw.write(java.util.Base64.getEncoder().encodeToString(c.getEncoded()).replaceAll("(.{64})", "$1\n"));
         sw.write("\n-----END CERTIFICATE-----\n");
      } catch (CertificateEncodingException var5) {
         var5.printStackTrace();
      }

      return sw.toString();
   }

   public static String getContextPath(HttpServletRequest request) {
      return StringUtils.isEmpty(request.getContextPath()) ? "/" : request.getContextPath();
   }

   private static NodeList queryAssertion(Document document, String assertionXpath) throws XPathExpressionException {
      String assertionExpr = "/saml:Assertion";
      String signatureExpr = "ds:Signature/ds:SignedInfo/ds:Reference";
      String signedAssertionQuery = "/samlp:Response/saml:Assertion/ds:Signature/ds:SignedInfo/ds:Reference";
      NodeList nodeList = query(document, signedAssertionQuery, null);
      String nameQuery;
      if (nodeList.getLength() == 0) {
         String signedMessageQuery = "/samlp:Response/ds:Signature/ds:SignedInfo/ds:Reference";
         nodeList = query(document, signedMessageQuery, null);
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
      return query(document, nameQuery, null);
   }

   public static Map<String, List<String>> getAttributes(Document samlResponseDocument) throws XPathExpressionException, SamlException {
      HashMap<String, List<String>> attributes = new HashMap<>();
      NodeList nodes = queryAssertion(samlResponseDocument, "/saml:AttributeStatement/saml:Attribute");
      if (nodes.getLength() != 0) {
         for (int i = 0; i < nodes.getLength(); i++) {
            NamedNodeMap attrName = nodes.item(i).getAttributes();
            String attName = attrName.getNamedItem("Name").getNodeValue();
            if (attributes.containsKey(attName)) {
               throw new SamlException("Found an Attribute element with duplicated Name", 37);
            }

            NodeList childrens = nodes.item(i).getChildNodes();
            List<String> attrValues = new ArrayList<>();

            for (int j = 0; j < childrens.getLength(); j++) {
               if ("AttributeValue".equals(childrens.item(j).getLocalName())) {
                  attrValues.add(childrens.item(j).getTextContent());
               }
            }

            attributes.put(attName, attrValues);
         }

         LOGGER.log(Level.FINE, "SAMLResponse has attributes: {0}", attributes.toString());
      } else {
         LOGGER.log(Level.FINE, "SAMLResponse has no attributes");
      }

      return attributes;
   }

   private static HashMap<String, String> getNameIdData(Document samlResponseDocument) throws Exception {
      HashMap<String, String> nameIdData = new HashMap<>();
      NodeList nameIdNodes = queryAssertion(samlResponseDocument, "/saml:Subject/saml:NameID");
      if (nameIdNodes != null && nameIdNodes.getLength() == 1) {
         Element nameIdElem = (Element)nameIdNodes.item(0);
         if (nameIdElem != null) {
            String value = nameIdElem.getTextContent();
            if (value.isEmpty()) {
               throw new SamlException("An empty NameID value found", 39);
            }

            nameIdData.put("Value", value);
            if (nameIdElem.hasAttribute("Format")) {
               nameIdData.put("Format", nameIdElem.getAttribute("Format"));
            }
         }

         return nameIdData;
      } else {
         throw new SamlException("No name id found in Document.", 38);
      }
   }

   public static HashMap<String, String> getUserDetails(Document samlResponseDocument) throws Exception {
      HashMap<String, String> details = new HashMap<>();
      if (samlResponseDocument == null) {
         throw new SamlException("SAML Response could not be processed", 13);
      } else {
         HashMap<String, String> nameIdData = getNameIdData(samlResponseDocument);
         if (!nameIdData.isEmpty()) {
            LOGGER.log(Level.FINE, "SAMLResponse has NameID --> {0}", nameIdData.get("Value"));
            details.put("userName", nameIdData.get("Value"));
         }

         if (!nameIdData.isEmpty() && nameIdData.containsKey("Format")) {
            LOGGER.log(Level.FINE, "SAMLResponse has NameID Format --> {0}", nameIdData.get("Format"));
            details.put("nameFormat", nameIdData.get("Format"));
         }

         return details;
      }
   }

   public static SamlAuthHandler getSamlAuthHandler() {
      if (samlAuthHandler == null) {
         String authHandlerClass = System.getProperty("SamlAuthHandler");
         if (authHandlerClass == null) {
            samlAuthHandler = AuthUtil.getAuthHandler();
            return samlAuthHandler;
         }

         try {
            samlAuthHandler = (SamlAuthHandler)Class.forName(authHandlerClass).newInstance();
         } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var2) {
            throw new RuntimeException("Unable to instantiate AuthHandler class :: " + authHandlerClass);
         }
      }

      return samlAuthHandler;
   }

   public static byte[] sign(String data, PrivateKey key, String signAlgorithm) throws NoSuchAlgorithmException, InvalidKeyException, SignatureException {
      Signature instance = Signature.getInstance(signatureAlgConversion(signAlgorithm));
      instance.initSign(key);
      instance.update(data.getBytes());
      return instance.sign();
   }

   public static void validateLogoutDocument(SamlSettings settings, Document samlLogoutDocument, String type) throws XPathExpressionException, SamlException {
      processSignedElements(settings, samlLogoutDocument, type);
      String logoutpath = type.equals("SAMLRequest") ? "/samlp:LogoutRequest/ds:Signature" : "/samlp:LogoutResponse/ds:Signature";
      X509Certificate cert = settings.getIdpx509cert();
      if (!validateSign(samlLogoutDocument, cert, logoutpath)) {
         throw new SamlException("Signature validation failed. SAML logout rejected", 36);
      }
   }

   private static void processSignedElements(SamlSettings settings, Document samlLogoutDocument, String type) throws XPathExpressionException, SamlException {
      String logoutType = type.equals("SAMLRequest") ? "LogoutRequest" : "LogoutResponse";
      NodeList signNodes = query(samlLogoutDocument, "//ds:Signature", null);
      Node signNode = signNodes.item(0);
      if (signNode == null) {
         throw new SamlException("Signature Element doesn't exist in SAML " + logoutType + ", it is rejected", 35);
      } else {
         String signedElement = "{" + signNode.getParentNode().getNamespaceURI() + "}" + signNode.getParentNode().getLocalName();
         String logoutTag = "{urn:oasis:names:tc:SAML:2.0:protocol}" + logoutType;
         if (!signedElement.equals(logoutTag)) {
            throw new SamlException("Invalid Signature Element " + signedElement + " SAML Logout " + logoutType + " rejected", 24);
         } else {
            Node idNode = signNode.getParentNode().getAttributes().getNamedItem("ID");
            if (idNode != null && idNode.getNodeValue() != null && !idNode.getNodeValue().isEmpty()) {
               String idValue = idNode.getNodeValue();
               NodeList refNodes = query(null, "ds:SignedInfo/ds:Reference", signNode);
               if (refNodes.getLength() == 1) {
                  Node refNode = refNodes.item(0);
                  Node seiNode = refNode.getAttributes().getNamedItem("URI");
                  if (seiNode != null && seiNode.getNodeValue() != null && !seiNode.getNodeValue().isEmpty()) {
                     String sei = seiNode.getNodeValue().substring(1);
                     if (!sei.equals(idValue)) {
                        throw new SamlException("Found an invalid Signed Element. SAML " + logoutType + " rejected", 27);
                     }
                  }
               } else {
                  throw new SamlException("Unexpected number of Reference nodes found for signature. SAML " + logoutType + " rejected", 30);
               }
            } else {
               throw new SamlException("Signed Element must contain an ID. SAML " + logoutType + " rejected", 25);
            }
         }
      }
   }
}
