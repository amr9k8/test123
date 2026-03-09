package com.adventnet.iam.xss;

import java.io.Writer;
import org.htmlunit.cyberneko.HTMLElements;
import org.htmlunit.cyberneko.filters.HTMLWriterFilter;
import org.htmlunit.cyberneko.xerces.xni.Augmentations;
import org.htmlunit.cyberneko.xerces.xni.XMLString;
import org.htmlunit.cyberneko.xerces.xni.XNIException;

public class UnEncodedWriter extends HTMLWriterFilter {
   public UnEncodedWriter(Writer writer, String encoding) {
      super(writer, encoding, new HTMLElements());
   }

   protected void printCharacters(XMLString text, boolean normalize) {
      if (normalize) {
         for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '\n') {
               this.printer_.print(c);
            } else {
               this.printer_.println();
            }
         }
      } else {
         for (int ix = 0; ix < text.length(); ix++) {
            char c = text.charAt(ix);
            this.printer_.print(c);
         }
      }

      this.printer_.flush();
   }

   public void doctypeDecl(String root, String publicId, String systemId, Augmentations augs) throws XNIException {
      this.printer_.print("<!DOCTYPE ");
      this.printer_.print(root);
      if (publicId == null && systemId != null) {
         this.printer_.print(" SYSTEM \"");
         this.printer_.print(systemId);
         this.printer_.print("\"");
      } else if (publicId != null) {
         this.printer_.print(" PUBLIC \"");
         this.printer_.print(publicId);
         this.printer_.print("\"");
         if (systemId != null) {
            this.printer_.print(" \"");
            this.printer_.print(systemId);
            this.printer_.print("\"");
         }
      }

      this.printer_.print(">");
      this.printer_.flush();
      super.doctypeDecl(root, publicId, systemId, augs);
   }
}
