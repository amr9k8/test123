package com.zoho.waf.agent.tip;

import com.google.common.io.BaseEncoding;
import com.zoho.security.validator.zip.ZSecZipSanitizer;
import com.zoho.security.validator.zip.ZipSanitizerRule;
import com.zoho.waf.util.HttpCall;
import com.zoho.waf.util.IPUtil;
import java.io.File;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.logging.Logger;
import net.openhft.hashing.LongTupleHashFunction;

public class TipAgentUtil {
   private static final Logger LOGGER = Logger.getLogger(TipAgentUtil.class.getName());
   private static final String REQUEST_METHOD = "GET";

   public static byte[] getXXHashAsByteArray(String identifier) {
      if (identifier == null) {
         return null;
      } else {
         long[] hashOutputs = LongTupleHashFunction.xx128().hashBytes(identifier.getBytes());
         long msb = hashOutputs[1];
         long lsb = hashOutputs[0];
         ByteBuffer byteBuffer = ByteBuffer.allocate(16);
         byteBuffer.putLong(msb);
         byteBuffer.putLong(lsb);
         return byteBuffer.array();
      }
   }

   public static byte[] getFileHashAsByteArray(String identifier) {
      return BaseEncoding.base16().decode(identifier.toUpperCase());
   }

   public static byte[] getIPv4AsByteArray(String ipv4) {
      return IPUtil.parseIPv4Address(ipv4).getAddress();
   }

   public static byte[] getIPLongAsByteArray(String ipv4) {
      long value = IPUtil.ipToLong(ipv4);
      ByteBuffer buffer = ByteBuffer.allocate(8);
      buffer.putLong(value);
      return buffer.array();
   }

   public static byte[] getIPv6AsByteArray(String ipv6) {
      return IPUtil.parseAddress(ipv6).getAddress();
   }

   static InputStream getResponseStream(String url) throws Exception {
      HttpCall httpCall = new HttpCall(url, "GET");
      if (httpCall.getResponseCode() == 200) {
         return httpCall.getResponseStream();
      } else {
         throw new TIPAgentException(TIPAgentException.TIPAgentErrorCode.CONNECTION_REFUSED.getMessage());
      }
   }

   static void unzip(File zipFile, String destDir) {
      File destDirectory = new File(destDir);
      if (!destDirectory.exists()) {
         destDirectory.mkdirs();
      }

      ZSecZipSanitizer.extract(new ZipSanitizerRule(), zipFile, destDirectory);
   }

   public static byte[] getByteArrayFromLong(long value) {
      byte[] byteArray = new byte[8];

      for (int i = 0; i < 8; i++) {
         byteArray[i] = (byte)(value >> i * 8);
      }

      return byteArray;
   }
}
