package com.adventnet.iam.security;

public class TempFileName {
   private static final int FINE_NAME_PATH_ATTRUBUTE_LIMIT = 100;
   private final String path;
   private final String requestId;
   private final long threadId;

   public TempFileName(String path, String requestId, long threadId) {
      this.path = path;
      this.requestId = requestId;
      this.threadId = threadId;
   }

   public TempFileName(String path) {
      this(path, SecurityUtil.getCurrentRequestID(), Thread.currentThread().getId());
   }

   public TempFileName(ActionRule actionRule) {
      this(actionRule.getTempFileNamePathAttribute());
   }

   public TempFileName() {
      this((String)null);
   }

   public static String trimPath(String path) {
      if (path == null) {
         return "";
      } else {
         String alphanumericPath = path.replaceAll("\\W+", "_");
         String truncatedPath = alphanumericPath.length() > 100 ? alphanumericPath.substring(0, 100) : alphanumericPath;
         return trimUnderscore(truncatedPath);
      }
   }

   private static String trimUnderscore(String s) {
      char[] value = s.toCharArray();
      int len = value.length;
      int st = 0;
      char[] val = value;

      while (st < len && val[st] == '_') {
         st++;
      }

      while (st < len && val[len - 1] == '_') {
         len--;
      }

      return st <= 0 && len >= value.length ? s : s.substring(st, len);
   }

   public String getPath() {
      return this.path;
   }

   public String getRequestId() {
      return this.requestId;
   }

   public long threadId() {
      return this.threadId;
   }

   public String getTempFileName() {
      StringBuilder sb = new StringBuilder();
      if (this.path != null && !this.path.isEmpty()) {
         sb.append(this.path).append('_');
      }

      if (this.requestId != null) {
         sb.append(this.requestId).append('_').append(this.threadId).append('_');
      }

      return sb.append(System.currentTimeMillis()).toString();
   }
}
