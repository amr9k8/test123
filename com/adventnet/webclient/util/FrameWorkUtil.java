package com.adventnet.webclient.util;

import com.adventnet.webclient.ClientException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.Enumeration;
import java.util.Properties;
import java.util.Vector;
import javax.servlet.http.HttpServletRequest;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.ErrorListener;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.EntityResolver;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;

public class FrameWorkUtil {
   private static FrameWorkUtil frameWorkUtil = getInstance();
   private Properties dtdMappings = new Properties();

   private FrameWorkUtil() {
   }

   public void registerDtdMapping(String publicId, String location) throws ClientException {
      if (!this.dtdMappings.containsKey(publicId)) {
         if (!location.startsWith("/")) {
            location = "/" + location;
         }

         this.dtdMappings.setProperty(publicId, location);
      }
   }

   public Properties getDtdMappings() {
      return this.dtdMappings;
   }

   public static FrameWorkUtil getInstance() {
      if (frameWorkUtil == null) {
         frameWorkUtil = new FrameWorkUtil();
      }

      return frameWorkUtil;
   }

   public Properties getParameters(HttpServletRequest request) {
      Properties parameters = new Properties();
      Enumeration enum = request.getParameterNames();

      while (enum.hasMoreElements()) {
         String param = (String)enum.nextElement();
         String value = request.getParameter(param);
         if (value != null && !value.equalsIgnoreCase("null") && !value.equalsIgnoreCase("")) {
            parameters.put(param, value);
         }
      }

      return parameters;
   }

   public Vector getExceptionsThrown(String className, String methodName) throws ClientException {
      Vector exceptionsThrown = new Vector();
      Class[] exceptionTypes = null;
      Class cls = null;

      try {
         cls = Class.forName(className);
      } catch (ClassNotFoundException var8) {
         throw new ClientException("ClassNotFoundException " + var8.getMessage());
      }

      Method[] methods = cls.getMethods();

      for (int i = 0; i < methods.length; i++) {
         if (methods[i].getName().equals(methodName)) {
            exceptionTypes = methods[i].getExceptionTypes();
         }
      }

      if (exceptionTypes != null) {
         for (int ix = 0; ix < exceptionTypes.length; ix++) {
            exceptionsThrown.addElement(exceptionTypes[ix].getName());
         }
      }

      return exceptionsThrown;
   }

   public Element getRootElement(InputStream xmlStream, InputStream dtdStream, boolean validation) throws ClientException {
      DocumentBuilderFactory domBuilderFactory = DocumentBuilderFactory.newInstance();
      DocumentBuilder domBuilder = null;
      domBuilderFactory.setValidating(validation);

      try {
         domBuilder = domBuilderFactory.newDocumentBuilder();
      } catch (ParserConfigurationException var12) {
         throw new ClientException("Exception while getting reference to DocumentBuilder", var12);
      }

      Document document = null;
      Element rootElement = null;
      if (xmlStream == null) {
         throw new ClientException("Illegal Argument");
      } else {
         try {
            EntityResolver entityResolver = null;
            EntityResolverImpl var16;
            if (dtdStream != null) {
               var16 = new EntityResolverImpl(dtdStream, this.dtdMappings);
            } else {
               var16 = new EntityResolverImpl(this.dtdMappings);
            }

            domBuilder.setEntityResolver(var16);
            ErrorHandler errHandler = new ErrorHandlerImpl();
            domBuilder.setErrorHandler(errHandler);
            document = domBuilder.parse(xmlStream);
         } catch (SAXException var10) {
            throw new ClientException("SAXException while parsing the document", var10);
         } catch (IOException var11) {
            throw new ClientException("IOException while parsing the document", var11);
         }

         rootElement = document.getDocumentElement();
         rootElement.normalize();
         return rootElement;
      }
   }

   public Element getRootElement(String absoluteFileName, String dtdFileName, boolean validation) throws ClientException {
      DocumentBuilderFactory domBuilderFactory = DocumentBuilderFactory.newInstance();
      DocumentBuilder domBuilder = null;
      domBuilderFactory.setValidating(validation);

      try {
         domBuilder = domBuilderFactory.newDocumentBuilder();
      } catch (ParserConfigurationException var13) {
         throw new ClientException("Exception while getting reference to DocumentBuilder", var13);
      }

      Document document = null;
      Element rootElement = null;
      File file = new File(absoluteFileName);

      try {
         EntityResolver entityResolver = null;
         EntityResolverImpl var17;
         if (dtdFileName != null) {
            var17 = new EntityResolverImpl(dtdFileName);
         } else {
            var17 = new EntityResolverImpl(this.dtdMappings);
         }

         domBuilder.setEntityResolver(var17);
         ErrorHandler errHandler = new ErrorHandlerImpl();
         domBuilder.setErrorHandler(errHandler);
         document = domBuilder.parse(file);
      } catch (SAXException var11) {
         throw new ClientException("SAXException while parsing the document", var11);
      } catch (IOException var12) {
         throw new ClientException("IOException while parsing the document", var12);
      }

      rootElement = document.getDocumentElement();
      rootElement.normalize();
      return rootElement;
   }

   public void writeXml(String absoluteFileName, Element rootElement, Properties outputProperties) throws ClientException {
      TransformerFactory transformerFactory = TransformerFactory.newInstance();
      Transformer transformer = null;

      try {
         transformer = transformerFactory.newTransformer();
      } catch (TransformerConfigurationException var12) {
         throw new ClientException("Exception while getting reference to Transformer", var12);
      }

      transformer.setOutputProperty("indent", "yes");
      ErrorListener errorListener = new ErrorListenerImpl();
      transformer.setErrorListener(errorListener);
      File file = new File(absoluteFileName);
      if (outputProperties != null) {
         Enumeration propertyNames = outputProperties.propertyNames();

         while (propertyNames.hasMoreElements()) {
            String propertyName = (String)propertyNames.nextElement();
            String propertyValue = outputProperties.getProperty(propertyName);
            transformer.setOutputProperty(propertyName, propertyValue);
         }
      }

      DOMSource domSource = new DOMSource(rootElement);
      StreamResult streamResult = new StreamResult(file);

      try {
         transformer.transform(domSource, streamResult);
      } catch (TransformerException var11) {
         throw new ClientException(var11.getMessage());
      }
   }

   public Properties getAllAttributes(Node node) {
      if (node == null) {
         return null;
      } else {
         Properties attributes = new Properties();
         NamedNodeMap nodeMap = node.getAttributes();
         int len = nodeMap.getLength();

         for (int j = 0; j < len; j++) {
            Node attributeNode = nodeMap.item(j);
            String attributeName = attributeNode.getNodeName();
            String attributeValue = attributeNode.getNodeValue();
            attributes.setProperty(attributeName, attributeValue);
         }

         return attributes;
      }
   }

   public Object createInstance(String className) throws ClientException {
      Class klass = null;
      Object obj = null;

      try {
         Thread currentThread = Thread.currentThread();
         ClassLoader loader = currentThread.getContextClassLoader();
         klass = loader.loadClass(className);
      } catch (ClassNotFoundException var8) {
         ClientException ce = new ClientException("ClassNotFoundException : " + var8.getMessage());
         throw ce;
      }

      try {
         return klass.newInstance();
      } catch (InstantiationException var6) {
         ClientException ce = new ClientException("InstantiationException : " + var6.getMessage());
         throw ce;
      } catch (IllegalAccessException var7) {
         ClientException cex = new ClientException("IllegalAccessException : " + var7.getMessage());
         throw cex;
      }
   }
}
