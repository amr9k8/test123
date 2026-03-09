package com.adventnet.iam.xss;

import java.util.Hashtable;
import org.htmlunit.cyberneko.filters.DefaultFilter;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.NamespaceContext;
import org.htmlunit.cyberneko.xerces.xni.QName;
import org.htmlunit.cyberneko.xerces.xni.XMLAttributes;
import org.htmlunit.cyberneko.xerces.xni.XMLLocator;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.htmlunit.cyberneko.xerces.xni.XNIException;

public class ElementRemover extends DefaultFilter {
   protected static final Object NULL = new Object();
   protected Hashtable fAcceptedElements = new Hashtable();
   protected Hashtable fRemovedElements = new Hashtable();
   protected int fElementDepth;
   protected int fRemovalElementDepth;

   public void acceptElement(String element, String[] attributes) {
      Object key = element.toLowerCase();
      Object value = NULL;
      if (attributes != null) {
         String[] newarray = new String[attributes.length];

         for (int i = 0; i < attributes.length; i++) {
            newarray[i] = attributes[i].toLowerCase();
         }

         value = attributes;
      }

      this.fAcceptedElements.put(key, value);
   }

   public void removeElement(String element) {
      Object key = element.toLowerCase();
      Object value = NULL;
      this.fRemovedElements.put(key, value);
   }

   public void startDocument(XMLLocator locator, String encoding, NamespaceContext nscontext, Augmentations augs) throws XNIException {
      this.fElementDepth = 0;
      this.fRemovalElementDepth = Integer.MAX_VALUE;
      super.startDocument(locator, encoding, nscontext, augs);
   }

   public void startDocument(XMLLocator locator, String encoding, Augmentations augs) throws XNIException {
      this.startDocument(locator, encoding, null, augs);
   }

   public void startElement(QName element, XMLAttributes attributes, Augmentations augs) throws XNIException {
      if (this.fElementDepth <= this.fRemovalElementDepth && this.handleOpenTag(element, attributes)) {
         super.startElement(element, attributes, augs);
      }

      this.fElementDepth++;
   }

   public void emptyElement(QName element, XMLAttributes attributes, Augmentations augs) throws XNIException {
      if (this.fElementDepth <= this.fRemovalElementDepth && this.handleOpenTag(element, attributes)) {
         super.emptyElement(element, attributes, augs);
      }
   }

   public void comment(XMLString text, Augmentations augs) throws XNIException {
      if (this.fElementDepth <= this.fRemovalElementDepth) {
         super.comment(text, augs);
      }
   }

   public void processingInstruction(String target, XMLString data, Augmentations augs) throws XNIException {
      if (this.fElementDepth <= this.fRemovalElementDepth) {
         super.processingInstruction(target, data, augs);
      }
   }

   public void characters(XMLString text, Augmentations augs) throws XNIException {
      if (this.fElementDepth <= this.fRemovalElementDepth) {
         super.characters(text, augs);
      }
   }

   public void startCDATA(Augmentations augs) throws XNIException {
      if (this.fElementDepth <= this.fRemovalElementDepth) {
         super.startCDATA(augs);
      }
   }

   public void endCDATA(Augmentations augs) throws XNIException {
      if (this.fElementDepth <= this.fRemovalElementDepth) {
         super.endCDATA(augs);
      }
   }

   public void endElement(QName element, Augmentations augs) throws XNIException {
      if (this.fElementDepth <= this.fRemovalElementDepth && this.elementAccepted(element.getRawname())) {
         super.endElement(element, augs);
      }

      this.fElementDepth--;
      if (this.fElementDepth == this.fRemovalElementDepth) {
         this.fRemovalElementDepth = Integer.MAX_VALUE;
      }
   }

   protected boolean elementAccepted(String element) {
      Object key = element.toLowerCase();
      return this.fAcceptedElements.containsKey(key);
   }

   protected boolean elementRemoved(String element) {
      Object key = element.toLowerCase();
      return this.fRemovedElements.containsKey(key);
   }

   protected boolean handleOpenTag(QName element, XMLAttributes attributes) {
      if (!this.elementAccepted(element.getRawname())) {
         if (this.elementRemoved(element.getRawname())) {
            this.fRemovalElementDepth = this.fElementDepth;
         }

         return false;
      } else {
         Object key = element.getRawname().toLowerCase();
         Object value = this.fAcceptedElements.get(key);
         if (value != NULL) {
            String[] anames = (String[])value;
            int attributeCount = attributes.getLength();

            label35:
            for (int i = 0; i < attributeCount; i++) {
               String aname = attributes.getQName(i).toLowerCase();

               for (int j = 0; j < anames.length; j++) {
                  if (anames[j].equals(aname)) {
                     continue label35;
                  }
               }

               attributes.removeAttributeAt(i--);
               attributeCount--;
            }
         } else {
            attributes.removeAllAttributes();
         }

         return true;
      }
   }
}
