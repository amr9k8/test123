package com.zoho.waf.api.ma.client.icap;

import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

class IcapClient implements Closeable {
   private static final Charset CHARSET_UTF8 = Charset.forName("UTF-8");
   private static final int BUFFER_SIZE = 32768;
   private static final int STD_RECEIVE_LENGTH = 8192;
   private static final int STD_SEND_LENGTH = 8192;
   private static final String VERSION = "1.0";
   private static final String USERAGENT = "IT-Kartellet ICAP Client/1.1";
   private static final String ICAPTERMINATOR = "\r\n\r\n";
   private static final String HTTPTERMINATOR = "0\r\n\r\n";
   private static final String STATUSCODE = "StatusCode";
   private String serverIP;
   private int port;
   private Socket client;
   private DataOutputStream out;
   private DataInputStream in;
   private String icapService;
   private int stdPreviewSize;
   private String tempString;
   private String originalFilename;
   private IcapResponse icapResponse;
   private static final Integer DEFAULT_PREV_SIZE = 1048576;
   private static final Logger LOGGER = Logger.getLogger(IcapClient.class.getName());

   private IcapClient(String icapService, String serverIP, int port) throws IOException {
      this.icapService = icapService;
      this.serverIP = serverIP;
      this.port = port;
      this.client = new Socket(serverIP, port);
   }

   public IcapClient(String serverIP, int port, String icapService, int previewSize) throws IOException {
      this(icapService, serverIP, port);
      OutputStream outToServer = this.client.getOutputStream();
      this.out = new DataOutputStream(outToServer);
      InputStream inFromServer = this.client.getInputStream();
      this.in = new DataInputStream(inFromServer);
      this.stdPreviewSize = previewSize;
   }

   public IcapClient(String serverIP, int port, String icapService, boolean isPreview) throws IOException, IcapClientException {
      this(icapService, serverIP, port);
      OutputStream outToServer = this.client.getOutputStream();
      this.out = new DataOutputStream(new BufferedOutputStream(outToServer, 32768));
      InputStream inFromServer = this.client.getInputStream();
      this.in = new DataInputStream(inFromServer);
      if (isPreview) {
         this.setStandardPreviewSizeFromServer();
      }
   }

   public void setStdPreviewSize(int stdPreviewSize) {
      this.stdPreviewSize = stdPreviewSize;
   }

   public int getStdPreviewSize() {
      return this.stdPreviewSize;
   }

   public boolean scanFile(InputStream fileInStream, Integer fileSize) throws IOException, IcapClientException {
      this.originalFilename = "/some/servers/uri";
      String httpRequest = this.getHTTPRequestForICAPRequest();
      String icapRequest = this.getICAPRequest(httpRequest.length());
      int supportedPreviewSize = this.stdPreviewSize;
      if (fileSize < this.stdPreviewSize) {
         supportedPreviewSize = fileSize;
      } else if (this.stdPreviewSize == 0) {
         supportedPreviewSize = -1;
      }

      if (supportedPreviewSize > DEFAULT_PREV_SIZE) {
         LOGGER.log(Level.INFO, "Preview Size exceeded the default size {0}", DEFAULT_PREV_SIZE);
         throw new IcapClientException(IcapClientErrorCode.DEFAULT_PREVIEW_SIZE_EXCEEDED, "Preview size for the request exceeds the default preview value");
      } else if (supportedPreviewSize > 0) {
         icapRequest = icapRequest + "Preview: " + supportedPreviewSize + "\r\n\r\n";
         this.sendICAPAndHTTPRequest(icapRequest, httpRequest);
         return this.sendAcutalRequestwithPreviewMode(supportedPreviewSize, fileInStream, fileSize);
      } else {
         icapRequest = icapRequest + "\r\n";
         this.sendICAPAndHTTPRequest(icapRequest, httpRequest);
         return this.sendActualRequest(fileInStream);
      }
   }

   private boolean sendAcutalRequestwithPreviewMode(int previewSize, InputStream fileInStream, int fileSize) throws IcapClientException, IOException {
      byte[] chunk = new byte[previewSize];
      if (fileInStream.read(chunk) == -1) {
         throw new IcapClientException(IcapClientErrorCode.INVALID_INPUT, "File is empty");
      } else {
         this.sendString(Integer.toHexString(previewSize) + "\r\n");
         this.sendBytes(chunk);
         this.sendString("\r\n");
         if (fileSize <= previewSize) {
            this.sendString("0; ieof\r\n\r\n", true);
         } else {
            this.sendString("0\r\n\r\n", true);
         }

         if (fileSize > previewSize) {
            String parseMe = this.getHeader("\r\n\r\n");
            Map<String, String> responseMap = this.parseHeader(parseMe);
            this.tempString = responseMap.get("StatusCode");
            if (this.tempString != null) {
               this.icapResponse = new IcapResponse(this.tempString, responseMap);
               int status = Integer.parseInt(this.tempString);
               switch (status) {
                  case 100:
                     break;
                  case 200:
                     return false;
                  case 204:
                     return true;
                  case 404:
                     throw new IcapClientException(IcapClientErrorCode.MALWARE_CONNECTION_FAILED, "404: ICAP Service not found");
                  default:
                     throw new IcapClientException(IcapClientErrorCode.MALWARE_CONNECTION_FAILED, "Server returned unknown status code:" + status);
               }
            }

            this.sendFileData(fileInStream);
            return this.getICAPResponseStatus();
         } else {
            return this.getICAPResponseStatus();
         }
      }
   }

   private boolean sendActualRequest(InputStream fileInStream) throws IcapClientException, IOException {
      this.sendFileData(fileInStream);
      return this.getICAPResponseStatus();
   }

   private void sendFileData(InputStream fileInStream) throws IcapClientException, IOException {
      byte[] buffer = new byte[8192];
      boolean isFileEmpty = true;

      int bytesRead;
      while ((bytesRead = fileInStream.read(buffer)) != -1) {
         isFileEmpty = false;
         this.sendString(Integer.toHexString(bytesRead) + "\r\n");
         this.out.write(buffer, 0, bytesRead);
         this.sendString("\r\n");
      }

      if (isFileEmpty) {
         throw new IcapClientException(IcapClientErrorCode.INVALID_INPUT, "File is empty");
      } else {
         this.sendString("0\r\n\r\n", true);
      }
   }

   private boolean getICAPResponseStatus() throws IcapClientException, IOException {
      String response = this.getHeader("\r\n\r\n");
      Map<String, String> responseMap = this.parseHeader(response);
      this.tempString = responseMap.get("StatusCode");
      if (this.tempString != null) {
         int status = Integer.parseInt(this.tempString);
         this.icapResponse = new IcapResponse(this.tempString, responseMap);
         if (status == 204) {
            return true;
         }

         if (status == 200) {
            response = this.getHeader("X-Virus-ID");
            if (response != null) {
               return false;
            }
         }
      }

      throw new IcapClientException(IcapClientErrorCode.INVALID_STATUS_CODE, "Unrecognized or no status code in response header.");
   }

   private String getICAPRequest(int httpRequestLength) throws IOException {
      return "REQMOD icap://"
         + this.serverIP
         + "/"
         + this.icapService
         + " ICAP/"
         + "1.0"
         + "\r\nHost: "
         + this.serverIP
         + "\r\nAllow: 204\r\nEncapsulated: req-hdr=0, req-body="
         + httpRequestLength
         + "\r\n";
   }

   private String getHTTPRequestForICAPRequest() throws IOException {
      return "POST /"
         + URLEncoder.encode(this.originalFilename, StandardCharsets.UTF_8.name())
         + " HTTP/1.1\r\nHost: "
         + this.serverIP
         + ":"
         + this.port
         + "\r\n\r\n";
   }

   private void sendICAPAndHTTPRequest(String icapRequest, String httpRequest) throws IOException {
      this.sendString(icapRequest);
      this.sendString(httpRequest);
   }

   private String getOptions() throws IOException, IcapClientException {
      String requestHeader = "OPTIONS icap://"
         + this.serverIP
         + "/"
         + this.icapService
         + " ICAP/"
         + "1.0"
         + "\r\nHost: "
         + this.serverIP
         + "\r\nUser-Agent: "
         + "IT-Kartellet ICAP Client/1.1"
         + "\r\nEncapsulated: null-body=0\r\n\r\n";
      this.sendString(requestHeader, true);
      return this.getHeader("\r\n\r\n");
   }

   private String getHeader(String terminator) throws IOException, IcapClientException {
      byte[] endofheader = terminator.getBytes(CHARSET_UTF8);
      byte[] buffer = new byte[8192];
      int offset = 0;

      int n;
      while (offset < 8192 && (n = this.in.read(buffer, offset, 1)) != -1) {
         offset += n;
         if (offset > endofheader.length + 13) {
            byte[] lastBytes = Arrays.copyOfRange(buffer, offset - endofheader.length, offset);
            if (Arrays.equals(endofheader, lastBytes)) {
               return new String(buffer, 0, offset, CHARSET_UTF8);
            }
         }
      }

      throw new IcapClientException(IcapClientErrorCode.ICAP_HEADER_ERROR, "Error in getHeader() method");
   }

   private Map<String, String> parseHeader(String response) {
      Map<String, String> headers = new HashMap<>();
      int x = response.indexOf(" ", 0);
      int y = response.indexOf(" ", x + 1);
      String statusCode = response.substring(x + 1, y);
      headers.put("StatusCode", statusCode);
      int i = response.indexOf("\r\n", y);
      i += 2;

      while (i + 2 != response.length() && response.substring(i).contains(":")) {
         int n = response.indexOf(":", i);
         String key = response.substring(i, n);
         n += 2;
         i = response.indexOf("\r\n", n);
         String value = response.substring(n, i);
         headers.put(key, value);
         i += 2;
      }

      return headers;
   }

   private void sendString(String requestHeader) throws IOException {
      this.sendString(requestHeader, false);
   }

   private void sendString(String requestHeader, boolean withFlush) throws IOException {
      this.out.write(requestHeader.getBytes(CHARSET_UTF8));
      if (withFlush) {
         this.out.flush();
      }
   }

   private void sendBytes(byte[] chunk) throws IOException {
      this.out.write(chunk);
   }

   @Override
   public void close() throws IOException {
      if (this.client != null) {
         this.client.close();
      }
   }

   private void setStandardPreviewSizeFromServer() throws IcapClientException, IOException {
      String parseMe = this.getOptions();
      Map<String, String> responseMap = this.parseHeader(parseMe);
      if (responseMap.get("StatusCode") != null) {
         int status = Integer.parseInt(responseMap.get("StatusCode"));
         this.icapResponse = new IcapResponse(responseMap.get("StatusCode"), responseMap);
         switch (status) {
            case 200:
               this.tempString = responseMap.get("Preview");
               if (this.tempString != null) {
                  this.stdPreviewSize = Integer.parseInt(this.tempString);
               }

               return;
            default:
               throw new IcapClientException(IcapClientErrorCode.PREVIEW_ERROR, "Could not get preview size from server");
         }
      } else {
         throw new IcapClientException(IcapClientErrorCode.PREVIEW_OPTIONS_ERROR, "Could not get options from server");
      }
   }

   public IcapResponse getIcapResponse() {
      return this.icapResponse;
   }

   public void setResponseTimeOut(int readTimeout) throws SocketException {
      this.client.setSoTimeout(readTimeout);
   }
}
