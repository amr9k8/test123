package com.adventnet.iam.security;

import com.zoho.security.agent.MultipartFile;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import org.json.JSONObject;

public class RequestPayloadEncryptor {
   private static final String CHARSET = "UTF-8";
   private static final String CRLF = "\r\n";
   private String publicKeyStr;
   private byte[] key;
   private byte[] iv;
   public static final String ENCRYPTED_DATA = "Encrypted-Data";
   public static final String BOUNDARY = "Boundary";
   public static final String ENCRYPTED_QS = "Encrypted-QS";
   public static final String ENCRYPTED_RB = "Encrypted-RB";
   public static final String ENCRYPTED_MD = "Encrypted-MD";
   static final String REQ_PUBLIC_KEY = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA1Q1Rer3W9MCnHSWPRtDnuF+LJagHGSA+Ga9behh6kzA1PxkxI1rB4GAuXOb8YPllj9yNLWy5ru3vSZM/hSHlRSkM9PA6MZj1vf0iLzDpSmc7pJhqOq9pkf9ziMk/VSAp7yBIdpPRpZImHTiIDqzacLvmUgqugs03OWAt6fq6SQIvBXre2J2p+7iP8rAffR7GZx+OdKwkzCgdQKgZiA7ToKmbNBqm0cmruwWZGVeuY2HnGUNKDot7rZJvtS+1OxIsRHGX/gAe+U6sDHUyAOLsIN4JLaDrPGQ7BYFkH5HddAivJ0rN8OqJzaq33CqYkUyhfKoQXTjbT7BJakeNdOe9kwIDAQAB";

   public RequestPayloadEncryptor() {
      this(
         "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA1Q1Rer3W9MCnHSWPRtDnuF+LJagHGSA+Ga9behh6kzA1PxkxI1rB4GAuXOb8YPllj9yNLWy5ru3vSZM/hSHlRSkM9PA6MZj1vf0iLzDpSmc7pJhqOq9pkf9ziMk/VSAp7yBIdpPRpZImHTiIDqzacLvmUgqugs03OWAt6fq6SQIvBXre2J2p+7iP8rAffR7GZx+OdKwkzCgdQKgZiA7ToKmbNBqm0cmruwWZGVeuY2HnGUNKDot7rZJvtS+1OxIsRHGX/gAe+U6sDHUyAOLsIN4JLaDrPGQ7BYFkH5HddAivJ0rN8OqJzaq33CqYkUyhfKoQXTjbT7BJakeNdOe9kwIDAQAB"
      );
   }

   public RequestPayloadEncryptor(String publicKey) {
      this.publicKeyStr = publicKey;
      this.key = EncryptUtil.getAESKey();
      this.iv = EncryptUtil.getAESGCMIV();
   }

   public String getEncryptionKey() throws Exception {
      byte[] keyIv = new byte[this.key.length + this.iv.length];
      ByteBuffer buffer = ByteBuffer.wrap(keyIv);
      buffer.put(this.key);
      buffer.put(this.iv);
      keyIv = buffer.array();
      return EncryptUtil.encryptEncryptionKey(keyIv, this.publicKeyStr);
   }

   public JSONObject getEncryptedPayloadWithKey(String data) throws Exception {
      JSONObject obj = new JSONObject();
      obj.put("Encrypted-Data", this.encryptPayload(data));
      obj.put("Waf-Encryption-Key", this.getEncryptionKey());
      return obj;
   }

   public JSONObject encryptRequestComponents(String queryString, String requestBody, Map<String, String> multipartParams, List<MultipartFile> multipartFiles) throws Exception {
      JSONObject encryptedData = new JSONObject();
      if (queryString != null) {
         encryptedData.put("Encrypted-QS", this.encryptPayload(queryString));
      }

      if (requestBody != null) {
         encryptedData.put("Encrypted-RB", this.encryptPayload(requestBody));
      }

      if (multipartParams != null || multipartFiles != null) {
         encryptedData.put("Encrypted-MD", this.encryptMultipartPayload(multipartParams, multipartFiles));
      }

      JSONObject result = new JSONObject();
      result.put("Encrypted-Data", encryptedData);
      result.put("Waf-Encryption-Key", this.getEncryptionKey());
      return result;
   }

   public String encryptPayload(String data) throws Exception {
      return this.encryptPayload(data.getBytes(StandardCharsets.UTF_8));
   }

   public String encryptPayload(byte[] data) throws Exception {
      byte[] encryptedData = EncryptUtil.encryptData(data, this.key, this.iv);
      return EncryptUtil.base64EncodeToString(encryptedData);
   }

   public OutputStream encryptFilestream(BufferedOutputStream out) throws Exception {
      return EncryptUtil.encryptFilestream(out, this.key, this.iv);
   }

   public JSONObject encryptMultipartPayload(Map<String, String> multipartParams, List<MultipartFile> multipartFiles) throws Exception {
      JSONObject obj = new JSONObject();
      String boundary = Long.toHexString(System.currentTimeMillis());
      byte[] multipartData = this.getMultipartData(boundary, multipartParams, multipartFiles);
      obj.put("Boundary", boundary);
      obj.put("Encrypted-Data", this.encryptPayload(multipartData));
      return obj;
   }

   public String encryptParams(Map<String, String> params) throws Exception {
      StringBuilder out = new StringBuilder();
      if (params != null) {
         for (Entry<String, String> entry : params.entrySet()) {
            String paramName = entry.getKey();
            String paramValue = entry.getValue();
            out.append(paramName).append("=").append(URLEncoder.encode(paramValue, "UTF-8")).append("&");
         }
      }

      if (out.length() > 0) {
         out.deleteCharAt(out.length() - 1);
      }

      return this.encryptPayload(out.toString());
   }

   byte[] getMultipartData(String boundary, Map<String, String> multipartParams, List<MultipartFile> multipartFiles) throws IOException {
      ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

      try {
         if (multipartParams != null) {
            for (Entry<String, String> entry : multipartParams.entrySet()) {
               this.addFormField(boundary, outputStream, entry.getKey(), entry.getValue());
            }
         }

         if (multipartFiles != null) {
            for (MultipartFile file : multipartFiles) {
               this.addFilePart(boundary, file, outputStream);
            }
         }

         outputStream.write(("--" + boundary + "--" + "\r\n").getBytes("UTF-8"));
         outputStream.flush();
      } finally {
         if (outputStream != null) {
            outputStream.close();
         }
      }

      return outputStream.toByteArray();
   }

   void addFilePart(String boundary, MultipartFile file, ByteArrayOutputStream outputStream) throws IOException {
      InputStream inputStream = null;

      try {
         outputStream.write(("--" + boundary + "\r\n").getBytes("UTF-8"));
         outputStream.write(("Content-Disposition: form-data; name=\"" + file.getFieldName() + "\"").getBytes("UTF-8"));
         outputStream.write("; filename=\"".getBytes("UTF-8"));
         outputStream.write(file.getFileName().getBytes("UTF-8"));
         outputStream.write("\"\r\n".getBytes("UTF-8"));
         outputStream.write(("Content-Type: " + file.getContentType() + "\r\n").getBytes("UTF-8"));
         outputStream.write("\r\n".getBytes("UTF-8"));
         outputStream.flush();
         if (file.getBytes() != null) {
            outputStream.write(file.getBytes());
         } else {
            byte[] buffer = new byte[4096];
            int bytesRead = -1;
            inputStream = file.getInputStream();

            while ((bytesRead = inputStream.read(buffer)) != -1) {
               outputStream.write(buffer, 0, bytesRead);
            }
         }

         outputStream.write("\r\n".getBytes("UTF-8"));
         outputStream.flush();
      } finally {
         if (inputStream != null) {
            inputStream.close();
         }
      }
   }

   void addFormField(String boundary, ByteArrayOutputStream outStream, String name, String value) throws IOException {
      outStream.write(("--" + boundary + "\r\n").getBytes("UTF-8"));
      outStream.write(("Content-Disposition: form-data; name=\"" + name + "\"" + "\r\n").getBytes("UTF-8"));
      outStream.write("Content-Type: text/plain; charset=UTF-8\r\n".getBytes("UTF-8"));
      outStream.write("\r\n".getBytes("UTF-8"));
      outStream.write(value.getBytes("UTF-8"));
      outStream.write("\r\n".getBytes("UTF-8"));
      outStream.flush();
   }
}
