package com.manageengine.idmf.fw.iamapps.server.saml;

import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.math.BigInteger;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Calendar;
import java.util.Date;
import java.util.Formatter;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Random;
import java.util.UUID;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import javax.xml.namespace.NamespaceContext;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpression;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import javax.xml.xpath.XPathFactoryConfigurationException;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.validator.routines.UrlValidator;
import org.apache.xml.security.Init;
import org.apache.xml.security.exceptions.XMLSecurityException;
import org.apache.xml.security.signature.XMLSignature;
import org.apache.xml.security.transforms.Transforms;
import org.apache.xml.security.utils.XMLUtils;
import org.bouncycastle.asn1.x509.X509Name;
import org.bouncycastle.x509.X509V3CertificateGenerator;
import org.json.JSONObject;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

public class SSOSAMLUtil extends SSOSAMLConstants {
   private static final Logger LOGGER = Logger.getLogger(SSOSAMLUtil.class.getName());

   public static String decode(String encodedString) {
      try {
         byte[] decoded = base64Decode(encodedString);

         try {
            ByteArrayOutputStream outputStream = new ByteArrayOutputStream(1024);
            Inflater inf = new Inflater(true);
            inf.setInput(decoded);
            byte[] message = new byte[1024];

            while (!inf.finished()) {
               int resultLength = inf.inflate(message);
               outputStream.write(message, 0, resultLength);
            }

            outputStream.flush();
            outputStream.close();
            inf.end();
            return outputStream.toString("UTF-8");
         } catch (DataFormatException var6) {
            LOGGER.log(Level.SEVERE, "The SAMLRequest was not deflated. Hence returning the Base64Decoded string. due to an exception :: ", var6.getMessage());
            return new String(decoded);
         }
      } catch (Exception var7) {
         throw new RuntimeException(var7);
      }
   }

   public static String base64Encode(String content) {
      try {
         return Base64.encodeBase64String(content.getBytes());
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, null, var2);
         return null;
      }
   }

   public static byte[] base64Decode(String encodedString) {
      try {
         return Base64.decodeBase64(encodedString);
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, null, var2);
         return null;
      }
   }

   public static byte[] asByteArray(UUID uuid) {
      long msb = uuid.getMostSignificantBits();
      long lsb = uuid.getLeastSignificantBits();
      byte[] buffer = new byte[16];

      for (int i = 0; i < 8; i++) {
         buffer[i] = (byte)(msb >>> 8 * (7 - i));
      }

      byte temp = buffer[0];
      buffer[0] = buffer[3];
      buffer[3] = temp;
      temp = buffer[1];
      buffer[1] = buffer[2];
      buffer[2] = temp;
      temp = buffer[4];
      buffer[4] = buffer[5];
      buffer[5] = temp;
      temp = buffer[6];
      buffer[6] = buffer[7];
      buffer[7] = temp;

      for (int i = 8; i < 16; i++) {
         buffer[i] = (byte)(lsb >>> 8 * (7 - i));
      }

      return buffer;
   }

   public static String getSAMLFingerPrint(X509Certificate cert, String shaMethod) {
      try {
         MessageDigest md = MessageDigest.getInstance(shaMethod);
         byte[] der = cert.getEncoded();
         md.update(der);
         byte[] digest = md.digest();
         String fingerPrint = byteArrayToHexString(digest);
         return getFormattedFingerPrint(fingerPrint);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
         return null;
      }
   }

   public static String byteArrayToHexString(byte[] bytes) {
      StringBuilder sb = new StringBuilder();
      Formatter formatter = new Formatter(sb);

      for (byte b : bytes) {
         formatter.format("%02x", b);
      }

      formatter.close();
      return sb.toString();
   }

   public static String getFormattedFingerPrint(String fingerPrint) {
      String formattedFingerPrint = "";

      try {
         formattedFingerPrint = fingerPrint.substring(0, 2);

         for (int i = 2; i < fingerPrint.length(); i += 2) {
            formattedFingerPrint = formattedFingerPrint + ":" + fingerPrint.substring(i, i + 2);
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
      }

      return formattedFingerPrint;
   }

   public static PublicKey getPublicKey(String publicKeyString) {
      try {
         byte[] keyBytes = base64Decode(publicKeyString);
         String algorithm = "RSA";
         X509EncodedKeySpec pubSpec = new X509EncodedKeySpec(keyBytes);
         KeyFactory factory = KeyFactory.getInstance(algorithm);
         return factory.generatePublic(pubSpec);
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, null, var5);
         return null;
      }
   }

   public static PrivateKey getPrivateKey(String privateKeyString) {
      try {
         byte[] keyBytes = base64Decode(privateKeyString);
         String algorithm = "RSA";
         PKCS8EncodedKeySpec privSpec = new PKCS8EncodedKeySpec(keyBytes);
         KeyFactory factory = KeyFactory.getInstance(algorithm);
         return factory.generatePrivate(privSpec);
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, null, var5);
         return null;
      }
   }

   public static X509V3CertificateGenerator getX509Cert(RSAPublicKey publickKey, String rsaShaAlgorithm) {
      return getX509Cert(publickKey, rsaShaAlgorithm, null);
   }

   public static X509V3CertificateGenerator getX509Cert(RSAPublicKey publickKey, String rsaShaAlgorithm, JSONObject certificateProps) {
      X509V3CertificateGenerator x509Cert = new X509V3CertificateGenerator();

      try {
         Hashtable attrs = new Hashtable();
         Vector ordering = new Vector();
         ordering.add(X509Name.CN);
         ordering.add(X509Name.OU);
         ordering.add(X509Name.O);
         ordering.add(X509Name.L);
         ordering.add(X509Name.ST);
         ordering.add(X509Name.C);
         attrs.put(X509Name.CN, CommonUtil.getProductName());
         attrs.put(X509Name.OU, "SSO");
         attrs.put(X509Name.O, "ZohoCorp");
         attrs.put(X509Name.L, "Chennai");
         attrs.put(X509Name.ST, "TN");
         attrs.put(X509Name.C, "IN");
         X509Name issuerDN = new X509Name(ordering, attrs);
         X509Name subjectDN = new X509Name(ordering, attrs);
         Date validFrom = new Date();
         validFrom.setTime(validFrom.getTime() - 600000L);
         Calendar cal = Calendar.getInstance();
         int var10000;
         if (certificateProps != null && certificateProps.has("CERTIFICATE_EXPIRY_DATE")) {
            var10000 = certificateProps.getInt("CERTIFICATE_EXPIRY_DATE");
         } else {
            IDMAPIFactory.getInstance();
            var10000 = IDMAPIFactory.getIdmApplicationsImpl().getDefaultSamlCertVal();
         }

         int years = var10000;
         cal.add(1, years);
         Date validTo = new Date();
         validTo.setTime(cal.getTime().getTime());
         x509Cert.setSignatureAlgorithm(rsaShaAlgorithm);
         x509Cert.setIssuerDN(issuerDN);
         x509Cert.setSubjectDN(subjectDN);
         x509Cert.setPublicKey(publickKey);
         x509Cert.setNotBefore(validFrom);
         x509Cert.setNotAfter(validTo);
         x509Cert.setSerialNumber(new BigInteger(128, new Random()));
      } catch (Exception var12) {
         LOGGER.log(Level.INFO, "Exception : {0}", var12.getMessage());
      }

      return x509Cert;
   }

   public static X509Certificate get509Cert(String certificateString) {
      InputStream input = null;

      Object cert;
      try {
         input = new ByteArrayInputStream(certificateString.getBytes(Charset.forName("UTF-8")));
         CertificateFactory cf = CertificateFactory.getInstance("X.509");
         Certificate certx = cf.generateCertificate(input);
         return (X509Certificate)certx;
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var14);
         cert = null;
      } finally {
         try {
            if (input != null) {
               input.close();
            }
         } catch (IOException var13) {
            LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var13);
         }
      }

      return (X509Certificate)cert;
   }

   public static Document stringToXMLDocument(String xmlString) {
      try {
         InputSource inputSource = new InputSource(new StringReader(xmlString));
         DocumentBuilderFactory docfactory = DocumentBuilderFactory.newInstance();
         docfactory.setNamespaceAware(true);
         docfactory.setExpandEntityReferences(false);
         docfactory.setAttribute("http://java.sun.com/xml/jaxp/properties/schemaLanguage", "http://www.w3.org/2001/XMLSchema");

         try {
            docfactory.setAttribute("http://xml.org/sax/features/external-general-entities", Boolean.FALSE);
            docfactory.setAttribute("http://xml.org/sax/features/external-parameter-entities", Boolean.FALSE);
            docfactory.setAttribute("http://apache.org/xml/features/disallow-doctype-decl", Boolean.TRUE);
            docfactory.setAttribute("http://javax.xml.XMLConstants/feature/secure-processing", Boolean.TRUE);
            docfactory.setAttribute("http://apache.org/xml/features/nonvalidating/load-external-dtd", Boolean.FALSE);
            docfactory.setAttribute("http://apache.org/xml/features/nonvalidating/load-dtd-grammar", Boolean.FALSE);
            docfactory.setFeature("http://javax.xml.XMLConstants/feature/secure-processing", true);
         } catch (Exception var11) {
            LOGGER.log(Level.SEVERE, "Exception when setting SAML response document attributes :: " + var11.getMessage());
         }

         DocumentBuilder builder = docfactory.newDocumentBuilder();
         Document doc = builder.parse(inputSource);
         XPath xpath = getXPathFactory().newXPath();

         try {
            XPathExpression expr = xpath.compile("//*[@ID]");
            NodeList nodeList = (NodeList)expr.evaluate(doc, XPathConstants.NODESET);

            for (int i = 0; i < nodeList.getLength(); i++) {
               Element elem = (Element)nodeList.item(i);
               Attr attr = (Attr)elem.getAttributes().getNamedItem("ID");
               elem.setIdAttributeNode(attr, true);
            }
         } catch (XPathExpressionException var12) {
            return null;
         }

         return doc;
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception when converting string to xml document :: " + var13.getMessage());
         return null;
      }
   }

   private static XPathFactory getXPathFactory() {
      try {
         return XPathFactory.newInstance(
            "http://java.sun.com/jaxp/xpath/dom", "com.sun.org.apache.xpath.internal.jaxp.XPathFactoryImpl", ClassLoader.getSystemClassLoader()
         );
      } catch (XPathFactoryConfigurationException var1) {
         LOGGER.log(Level.SEVERE, "Exception when setting the saml Response xpath factory :: " + var1.getMessage());
         return XPathFactory.newInstance();
      }
   }

   public static String addSign(Document document, PrivateKey key, X509Certificate certificate, String signAlgorithm, String digestAlgorithm, String cnMethod) throws XMLSecurityException, XPathExpressionException {
      try {
         if (document == null) {
            throw new IllegalArgumentException("Provided document was null");
         } else if (document.getDocumentElement() == null) {
            throw new IllegalArgumentException("The Xml Document has no root element.");
         } else if (key == null) {
            throw new IllegalArgumentException("Provided key was null");
         } else if (certificate == null) {
            throw new IllegalArgumentException("Provided certificate was null");
         } else {
            if (StringUtil.isNullOrEmpty(signAlgorithm)) {
               signAlgorithm = "http://www.w3.org/2000/09/xmldsig#rsa-sha1";
            }

            if (StringUtil.isNullOrEmpty(digestAlgorithm)) {
               digestAlgorithm = "http://www.w3.org/2000/09/xmldsig#sha1";
            }

            document.normalizeDocument();
            XMLSignature sig = new XMLSignature(document, null, signAlgorithm, cnMethod);
            Element root = document.getDocumentElement();
            document.setXmlStandalone(false);
            NodeList issuerNodes = query(document, "//saml:Issuer", null);
            Element elemToSign = null;
            if (issuerNodes.getLength() > 0) {
               Node issuer = issuerNodes.item(0);
               root.insertBefore(sig.getElement(), issuer.getNextSibling());
               elemToSign = (Element)issuer.getParentNode();
            }

            String id = elemToSign.getAttribute("ID");
            String reference = id;
            if (!id.isEmpty()) {
               elemToSign.setIdAttributeNS(null, "ID", true);
               reference = "#" + id;
            }

            Transforms transforms = new Transforms(document);
            transforms.addTransform("http://www.w3.org/2000/09/xmldsig#enveloped-signature");
            transforms.addTransform(cnMethod);
            sig.addDocument(reference, transforms, digestAlgorithm);
            sig.addKeyInfo(certificate);
            sig.sign(key);
            return convertDocumentToString(document);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception when signing the saml Response :: " + var13.getMessage());
         return null;
      }
   }

   public static String addSign(Node node, PrivateKey key, X509Certificate certificate, String signAlgorithm, String digestAlgorithm, String cnMethod) throws ParserConfigurationException, XPathExpressionException, XMLSecurityException {
      try {
         if (node == null) {
            throw new IllegalArgumentException("Provided node was null");
         } else {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setNamespaceAware(true);
            Document doc = dbf.newDocumentBuilder().newDocument();
            Node newNode = doc.importNode(node, true);
            doc.appendChild(newNode);
            return addSign(doc, key, certificate, signAlgorithm, digestAlgorithm, cnMethod);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception when signing the saml Response :: " + var9.getMessage());
         return null;
      }
   }

   public static NodeList query(Document dom, String query, Node context) throws XPathExpressionException {
      try {
         XPath xpath = getXPathFactory().newXPath();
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
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception when getting the saml Response document node :: " + var5.getMessage());
         return null;
      }
   }

   public static String convertDocumentToString(Document doc) {
      try {
         ByteArrayOutputStream baos = new ByteArrayOutputStream();
         XMLUtils.outputDOMc14nWithComments(doc, baos);
         return new String(baos.toByteArray(), StandardCharsets.UTF_8);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured when converting String to document");
         return null;
      }
   }

   public static void validateURL(String url) throws Exception {
      String[] schemes = new String[]{"http", "https"};
      UrlValidator urlValidator = new UrlValidator(schemes, 8L);
      if (!urlValidator.isValid(url)) {
         throw new Exception("idmf.iamapps.sso.saml.error.url_field_invalid");
      }
   }

   static {
      System.setProperty("org.apache.xml.security.ignoreLineBreaks", "true");
      Init.init();
   }
}
