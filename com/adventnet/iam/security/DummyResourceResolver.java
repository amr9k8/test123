package com.adventnet.iam.security;

import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import org.w3c.dom.ls.LSInput;
import org.w3c.dom.ls.LSResourceResolver;

public class DummyResourceResolver implements LSResourceResolver {
   @Override
   public LSInput resolveResource(String type, String namespaceURI, String publicId, String systemId, String baseURI) {
      return new LSInput() {
         @Override
         public void setSystemId(String systemId) {
         }

         @Override
         public void setStringData(String stringData) {
         }

         @Override
         public void setPublicId(String publicId) {
         }

         @Override
         public void setEncoding(String encoding) {
         }

         @Override
         public void setCharacterStream(Reader characterStream) {
         }

         @Override
         public void setCertifiedText(boolean certifiedText) {
         }

         @Override
         public void setByteStream(InputStream byteStream) {
         }

         @Override
         public void setBaseURI(String baseURI) {
         }

         @Override
         public String getSystemId() {
            return null;
         }

         @Override
         public String getStringData() {
            return null;
         }

         @Override
         public String getPublicId() {
            return null;
         }

         @Override
         public String getEncoding() {
            return null;
         }

         @Override
         public Reader getCharacterStream() {
            return new StringReader("<xs:schema xmlns:xs=\"http://www.w3.org/2001/XMLSchema\"/>");
         }

         @Override
         public boolean getCertifiedText() {
            return false;
         }

         @Override
         public InputStream getByteStream() {
            return null;
         }

         @Override
         public String getBaseURI() {
            return null;
         }
      };
   }
}
