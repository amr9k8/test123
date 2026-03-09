package com.adventnet.rss.xml;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.apache.crimson.tree.XmlDocument;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class XMLWriter {
   private Document doc = null;
   private Element rootElement = null;

   public XMLWriter() {
      try {
         DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
         DocumentBuilder db = dbf.newDocumentBuilder();
         this.doc = db.newDocument();
         this.rootElement = this.doc.createElement("ProjectInformation");
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public void write(String fileName) {
      OutputStreamWriter writer = null;

      try {
         writer = new OutputStreamWriter(new FileOutputStream(fileName), "ISO-8859-1");
         this.doc.appendChild(this.rootElement);
         XmlDocument xdoc = (XmlDocument)this.doc;
         xdoc.write(writer);
      } catch (Exception var13) {
         System.err.println("Error in writing the file: " + fileName);
         var13.printStackTrace();
      } finally {
         try {
            if (writer != null) {
               writer.flush();
               writer.close();
            }
         } catch (IOException var12) {
            System.err.println("Exception while writing file : " + fileName + " : " + var12);
         }
      }
   }

   public Element getRootElement() {
      return this.rootElement;
   }

   public Document getDocument() {
      return this.doc;
   }
}
