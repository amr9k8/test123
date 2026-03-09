package com.adventnet.persistence.xml;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class DOMHandler {
   public Element createElement(Document doc, String tagName) {
      return doc.createElement(tagName);
   }
}
