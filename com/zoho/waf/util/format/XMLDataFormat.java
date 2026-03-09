package com.zoho.waf.util.format;

import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.XMLUtil;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;

public class XMLDataFormat implements DataFormat<Element> {
   Document doc;
   Element element;

   public XMLDataFormat(Document doc, String tagName) {
      this.doc = doc;
      tagName = tagName == null ? "data" : tagName;
      this.element = doc.createElement(tagName);
   }

   public XMLDataFormat(Element element) {
      this.element = element;
      this.doc = element.getOwnerDocument();
   }

   @Override
   public Iterator<String> keys() {
      return getChildKeys(this.element).iterator();
   }

   @Override
   public void put(String key, Object value) {
      if (value != null) {
         if (value instanceof DataFormat) {
            this.putChildViaFormat(key, (DataFormat)value);
         }

         this.element.setAttribute(this.normalizeWriteKey(key), value.toString());
      }
   }

   @Override
   public Object get(String key) {
      String value = this.getString(key);
      if (value != null) {
         return value;
      } else {
         List<Element> elementList = XMLUtil.getChildElementsByTagName(this.element, this.normalizeWriteKey(key));
         return elementList.isEmpty() ? null : elementList;
      }
   }

   @Override
   public String getString(String key) {
      key = this.normalizeWriteKey(key);
      return this.element.hasAttribute(key) ? this.element.getAttribute(key) : null;
   }

   @Override
   public boolean isChild(Object value) {
      return value instanceof Element;
   }

   @Override
   public boolean isChildIterator(Object value) {
      return value instanceof List;
   }

   @Override
   public void putChild(String key, Object value) {
   }

   @Override
   public Object getFirstChild(String key) {
      return XMLUtil.getFirstChildElementByTagName(this.element, this.normalizeWriteKey(key));
   }

   @Override
   public Collection<DataFormat> getAllChildAsFormat(String componentKey) {
      Collection<Element> componentElements = XMLUtil.getChildElementsByTagName(this.element, this.normalizeWriteKey(componentKey));
      return !componentElements.isEmpty() ? componentElements.stream().map(XMLDataFormat::new).collect(Collectors.toList()) : null;
   }

   @Override
   public DataFormatIterator getAllChildFormatIterator(String key) {
      Collection componentElements = XMLUtil.getChildElementsByTagName(this.element, this.normalizeWriteKey(key));
      return new XMLDataFormatIterator(componentElements.iterator());
   }

   @Override
   public DataFormat getFirstChildAsFormat(String key) {
      Element componentElement = XMLUtil.getFirstChildElementByTagName(this.element, this.normalizeWriteKey(key));
      return componentElement != null ? new XMLDataFormat(componentElement) : null;
   }

   @Override
   public void putChildViaFormat(String key, DataFormat value) {
      if (value != null) {
         XMLDataFormat xmlRO = (XMLDataFormat)value;
         Element valueElement = (Element)this.doc.importNode(xmlRO.element, true);
         valueElement = (Element)this.doc.renameNode(valueElement, valueElement.getNamespaceURI(), this.normalizeWriteKey(key));
         this.element.appendChild(valueElement);
      }
   }

   @Override
   public void putChildViaFormat(String key, Collection<DataFormat> value) {
      if (value != null) {
         for (DataFormat ro : value) {
            this.putChildViaFormat(key, ro);
         }
      }
   }

   @Override
   public DataFormat getChildFormat(String key) {
      Element componentElement = XMLUtil.getFirstChildElementByTagName(this.element, this.normalizeWriteKey(key));
      return componentElement != null ? new XMLDataFormat(componentElement) : null;
   }

   public String normalizeWriteKey(String key) {
      return StringUtil.toLowerCase(key).replace('_', '-');
   }

   public static String normalizeReadKey(String key) {
      return StringUtil.toUpperCase(key).replace('-', '_');
   }

   public Element getOriginal() {
      return this.element;
   }

   @Override
   public FormatFactory getFormatterFactory() {
      return FormatFactory.XML;
   }

   public static Set<String> getChildKeys(Element element) {
      Set<String> keys = new HashSet<>();
      if (element.hasAttributes()) {
         NamedNodeMap attributes = element.getAttributes();

         for (int i = 0; i < attributes.getLength(); i++) {
            keys.add(normalizeReadKey(attributes.item(i).getNodeName()));
         }
      }

      if (element.hasChildNodes()) {
         for (Element childElement : XMLUtil.getChildElements(element)) {
            keys.add(normalizeReadKey(childElement.getNodeName().toUpperCase()));
         }
      }

      return keys;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getOriginal() {
      return this.getOriginal();
   }
}
