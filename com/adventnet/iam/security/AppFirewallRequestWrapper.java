package com.adventnet.iam.security;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;

public class AppFirewallRequestWrapper extends HttpServletRequestWrapper {
   public AppFirewallRequestWrapper(HttpServletRequest request) {
      super(request);
   }

   public String[] getParameterValues(String paramName) {
      SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)this.getAttribute(SecurityRequestWrapper.class.getName());
      return securedRequest != null ? securedRequest.getParameterValuesForLogging(paramName) : null;
   }

   public String getInputStreamContentforScanning() {
      SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)this.getAttribute(SecurityRequestWrapper.class.getName());
      return securedRequest != null ? securedRequest.getOriginalInputStreamContent() : null;
   }

   public String getFileContentforScanning(UploadedFileItem file) throws FileNotFoundException, IOException {
      String fileContent = null;
      return SecurityUtil.getFileAsString(file.getUploadedFileForValidation());
   }

   public List<UploadedFileItem> getMultiPartFiles() {
      SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)this.getAttribute(SecurityRequestWrapper.class.getName());
      return securedRequest != null ? securedRequest.getMultipartFiles() : null;
   }
}
