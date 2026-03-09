package com.adventnet.cache.dataobject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Serializable;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import javax.servlet.http.Cookie;

public class PageDetailsObject implements Serializable {
   private List<String[]> headerList;
   private List<Cookie> cookieList;
   private String type;
   private int status;
   private byte[] compressedBodyContent;
   private final int packetLen = 4196;

   public PageDetailsObject(List<String[]> headerList, List<Cookie> cookieList, String type, int status, byte[] unCompressedBodyContent) throws IOException {
      this.headerList = headerList;
      this.cookieList = cookieList;
      this.type = type;
      this.status = status;
      this.compressedBodyContent = this.compress(unCompressedBodyContent);
   }

   private byte[] compress(byte[] unCompressedBodyContent) throws IOException {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      GZIPOutputStream gos = new GZIPOutputStream(bytes);
      gos.write(unCompressedBodyContent);
      gos.close();
      return bytes.toByteArray();
   }

   public List<String[]> getHeaderList() {
      return this.headerList;
   }

   public void setHeaderList(List<String[]> headerList) {
      this.headerList = headerList;
   }

   public List<Cookie> getCookieList() {
      return this.cookieList;
   }

   public void setCookieList(List<Cookie> cookieList) {
      this.cookieList = cookieList;
   }

   public String getType() {
      return this.type;
   }

   public void setType(String type) {
      this.type = type;
   }

   public int getStatus() {
      return this.status;
   }

   public void setStatus(int status) {
      this.status = status;
   }

   public byte[] getCompressedBodyContent() {
      return this.compressedBodyContent;
   }

   public void setCompressedBodyContent(byte[] compressedBodyContent) {
      this.compressedBodyContent = compressedBodyContent;
   }

   public byte[] getUnCompressedBodyContent() throws IOException {
      GZIPInputStream zipStream = new GZIPInputStream(new ByteArrayInputStream(this.compressedBodyContent));
      ByteArrayOutputStream outStream = new ByteArrayOutputStream(this.compressedBodyContent.length);
      byte[] buffer = new byte[4196];
      int read = 0;

      while ((read = zipStream.read(buffer, 0, 4196)) != -1) {
         outStream.write(buffer, 0, read);
      }

      return outStream.toByteArray();
   }
}
