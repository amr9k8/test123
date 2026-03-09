package com.zoho.waf.util;

import java.util.List;
import java.util.Stack;
import org.jdom2.Document;
import org.jdom2.Element;
import org.xml.sax.Attributes;
import org.xml.sax.Locator;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

public class SAXHandler extends DefaultHandler {
   public static final String START_LINE_NUMBER = "START_LINE_NUMBER";
   public static final String START_COLUMN_NUMBER = "START_COLUMN_NUMBER";
   public static final String END_COLUMN_NUMBER = "END_COLUMN_NUMBER";
   public static final String END_LINE_NUMBER = "END_LINE_NUMBER";
   private Document doc;
   private Locator locator;
   private String textContent = "";
   private Stack<Element> elementStack = new Stack<>();

   public SAXHandler(Document doc) {
      this.doc = doc;
   }

   @Override
   public void setDocumentLocator(Locator locator) {
      this.locator = locator;
   }

   @Override
   public void startElement(String uri, String localName, String qName, Attributes attributes) throws SAXException {
      Element elementOpen = new Element(qName);
      if (!this.doc.hasRootElement()) {
         this.doc.setRootElement(elementOpen);
      }

      for (int i = 0; i < attributes.getLength(); i++) {
         if (!attributes.getQName(i).contains(":") && !attributes.getQName(i).contains("xmlns")) {
            elementOpen.setAttribute(attributes.getQName(i), attributes.getValue(i));
         }
      }

      elementOpen.setAttribute("START_LINE_NUMBER", String.valueOf(this.locator.getLineNumber()));
      elementOpen.setAttribute("START_COLUMN_NUMBER", String.valueOf(this.locator.getColumnNumber()));
      this.elementStack.push(elementOpen);
   }

   @Override
   public void characters(char[] ch, int start, int length) {
      if (!this.textContent.equals("")) {
         this.textContent = this.textContent + new String(ch, start, length);
      } else {
         this.textContent = new String(ch, start, length);
      }

      if (this.textContent.contains("\n")) {
         this.textContent = this.textContent.replace("\n", "").trim();
      }
   }

   @Override
   public void endElement(String uri, String localName, String qName) {
      Element elementClose = this.elementStack.pop();
      if (!this.elementStack.isEmpty()) {
         Element parent = this.elementStack.peek();
         if (!this.textContent.trim().equals("")) {
            elementClose.setText(this.textContent);
            this.textContent = "";
         }

         parent.addContent(elementClose);
      }

      elementClose.setAttribute("END_LINE_NUMBER", String.valueOf(this.locator.getLineNumber()));
      elementClose.setAttribute("END_COLUMN_NUMBER", String.valueOf(this.locator.getColumnNumber()));
   }

   public static void removeNumberAttributes(Element element) {
      if (element != null) {
         element.removeAttribute("START_COLUMN_NUMBER");
         element.removeAttribute("END_COLUMN_NUMBER");
         element.removeAttribute("START_LINE_NUMBER");
         element.removeAttribute("END_LINE_NUMBER");
         List<Element> children = element.getChildren();

         for (int j = 0; j < children.size(); j++) {
            removeNumberAttributes(children.get(j));
         }
      }
   }
}
