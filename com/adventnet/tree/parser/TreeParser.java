package com.adventnet.tree.parser;

import java.io.IOException;
import java.net.URL;
import java.util.Stack;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.ContentHandler;
import org.xml.sax.EntityResolver;
import org.xml.sax.ErrorHandler;
import org.xml.sax.InputSource;
import org.xml.sax.Locator;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.AttributesImpl;

public class TreeParser implements ContentHandler {
   private StringBuffer buffer;
   private TreeHandler handler;
   private Stack context;
   private EntityResolver resolver;

   public TreeParser(TreeHandler handler, EntityResolver resolver) {
      this.handler = handler;
      this.resolver = resolver;
      this.buffer = new StringBuffer(111);
      this.context = new Stack();
   }

   @Override
   public final void setDocumentLocator(Locator locator) {
   }

   @Override
   public final void startDocument() throws SAXException {
   }

   @Override
   public final void endDocument() throws SAXException {
   }

   @Override
   public final void startElement(String ns, String name, String qname, Attributes attrs) throws SAXException {
      this.dispatch(true);
      this.context.push(new Object[]{qname, new AttributesImpl(attrs)});
      if ("table-in-tree".equals(qname)) {
         this.handler.start_table_in_tree(attrs);
      } else if ("tables-in-tree".equals(qname)) {
         this.handler.start_tables_in_tree(attrs);
      } else if ("tree-definition".equals(qname)) {
         this.handler.start_tree_definition(attrs);
      } else if ("tree-definitions".equals(qname)) {
         this.handler.start_tree_definitions(attrs);
      } else if ("tree-identifier-columns".equals(qname)) {
         this.handler.start_tree_identifier_columns(attrs);
      }
   }

   @Override
   public final void endElement(String ns, String name, String qname) throws SAXException {
      this.dispatch(false);
      this.context.pop();
      if ("table-in-tree".equals(qname)) {
         this.handler.end_table_in_tree();
      } else if ("tables-in-tree".equals(qname)) {
         this.handler.end_tables_in_tree();
      } else if ("tree-definition".equals(qname)) {
         this.handler.end_tree_definition();
      } else if ("tree-definitions".equals(qname)) {
         this.handler.end_tree_definitions();
      } else if ("tree-identifier-columns".equals(qname)) {
         this.handler.end_tree_identifier_columns();
      }
   }

   @Override
   public final void characters(char[] chars, int start, int len) throws SAXException {
      this.buffer.append(chars, start, len);
   }

   @Override
   public final void ignorableWhitespace(char[] chars, int start, int len) throws SAXException {
   }

   @Override
   public final void processingInstruction(String target, String data) throws SAXException {
   }

   @Override
   public final void startPrefixMapping(String prefix, String uri) throws SAXException {
   }

   @Override
   public final void endPrefixMapping(String prefix) throws SAXException {
   }

   @Override
   public final void skippedEntity(String name) throws SAXException {
   }

   private void dispatch(boolean fireOnlyIfMixed) throws SAXException {
      if (!fireOnlyIfMixed || this.buffer.length() != 0) {
         Object[] ctx = (Object[])this.context.peek();
         String here = (String)ctx[0];
         Attributes attrs = (Attributes)ctx[1];
         if ("is-sibling-ordered".equals(here)) {
            if (fireOnlyIfMixed) {
               throw new IllegalStateException("Unexpected characters() event! (Missing DTD?)");
            }

            this.handler.handle_is_sibling_ordered(this.buffer.length() == 0 ? null : this.buffer.toString(), attrs);
         }

         if ("base-treenode-table".equals(here)) {
            if (fireOnlyIfMixed) {
               throw new IllegalStateException("Unexpected characters() event! (Missing DTD?)");
            }

            this.handler.handle_base_treenode_table(this.buffer.length() == 0 ? null : this.buffer.toString(), attrs);
         } else if ("treenode-table".equals(here)) {
            if (fireOnlyIfMixed) {
               throw new IllegalStateException("Unexpected characters() event! (Missing DTD?)");
            }

            this.handler.handle_treenode_table(this.buffer.length() == 0 ? null : this.buffer.toString(), attrs);
         } else if ("tree-type".equals(here)) {
            if (fireOnlyIfMixed) {
               throw new IllegalStateException("Unexpected characters() event! (Missing DTD?)");
            }

            this.handler.handle_tree_type(this.buffer.length() == 0 ? null : this.buffer.toString(), attrs);
         } else if ("table-name".equals(here)) {
            if (fireOnlyIfMixed) {
               throw new IllegalStateException("Unexpected characters() event! (Missing DTD?)");
            }

            this.handler.handle_table_name(this.buffer.length() == 0 ? null : this.buffer.toString(), attrs);
         } else if ("tree-info-table".equals(here)) {
            if (fireOnlyIfMixed) {
               throw new IllegalStateException("Unexpected characters() event! (Missing DTD?)");
            }

            this.handler.handle_tree_info_table(this.buffer.length() == 0 ? null : this.buffer.toString(), attrs);
         } else if ("column-name".equals(here)) {
            if (fireOnlyIfMixed) {
               throw new IllegalStateException("Unexpected characters() event! (Missing DTD?)");
            }

            this.handler.handle_column_name(this.buffer.length() == 0 ? null : this.buffer.toString(), attrs);
         }

         this.buffer.delete(0, this.buffer.length());
      }
   }

   public void parse(InputSource input) throws SAXException, ParserConfigurationException, IOException {
      parse(input, this);
   }

   public void parse(URL url) throws SAXException, ParserConfigurationException, IOException {
      parse(new InputSource(url.toExternalForm()), this);
   }

   public static void parse(InputSource input, TreeHandler handler) throws SAXException, ParserConfigurationException, IOException {
      parse(input, new TreeParser(handler, null));
   }

   public static void parse(URL url, TreeHandler handler) throws SAXException, ParserConfigurationException, IOException {
      parse(new InputSource(url.toExternalForm()), handler);
   }

   private static void parse(InputSource input, TreeParser recognizer) throws SAXException, ParserConfigurationException, IOException {
      SAXParserFactory factory = SAXParserFactory.newInstance();
      factory.setValidating(true);
      factory.setNamespaceAware(false);
      XMLReader parser = factory.newSAXParser().getXMLReader();
      parser.setContentHandler(recognizer);
      parser.setErrorHandler(recognizer.getDefaultErrorHandler());
      if (recognizer.resolver != null) {
         parser.setEntityResolver(recognizer.resolver);
      }

      parser.parse(input);
   }

   protected ErrorHandler getDefaultErrorHandler() {
      return new ErrorHandler() {
         @Override
         public void error(SAXParseException ex) throws SAXException {
            if (TreeParser.this.context.isEmpty()) {
               System.err.println("Missing DOCTYPE.");
            }

            throw ex;
         }

         @Override
         public void fatalError(SAXParseException ex) throws SAXException {
            throw ex;
         }

         @Override
         public void warning(SAXParseException ex) throws SAXException {
         }
      };
   }
}
