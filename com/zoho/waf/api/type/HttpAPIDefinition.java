package com.zoho.waf.api.type;

import com.zoho.waf.api.auth.Token;
import com.zoho.waf.api.auth.WAFPrincipal;
import com.zoho.waf.core.type.UploadedFileItem;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.util.error.GeneralException;
import java.util.List;
import java.util.Map;

public interface HttpAPIDefinition extends APIDefinition, HttpRequestDefinition {
   String getPath();

   WAFPrincipal getRemoteUserPrincipal();

   boolean isWebHttpAPI();

   boolean isMultiPartRequest();

   Token getAuthenticatedToken();

   boolean isWriteAPI();

   long getContentLengthFromHeader();

   void setHIPVerified(boolean var1);

   boolean isHIPVerified();

   Map<String, String[]> getParsedHeaderMap();

   void addValidatedHeader(String var1, String var2);

   boolean isValidatedHeader(String var1);

   Map<String, String> getParsedCookies();

   void addValidatedCookie(String var1, String var2);

   boolean isValidatedCookie(String var1);

   void setMethod(String var1);

   boolean isUserAuthorized(String var1);

   default void clean() {
   }

   @Override
   default APIDefinition.PROTOCOL getAPIProtocol() {
      return APIDefinition.PROTOCOL.HTTP;
   }

   Map<String, String[]> getParsedQueryParameterMap();

   void addValidatedQueryParam(String var1, String var2);

   String[] getQueryParameterValues(String var1);

   @Override
   String getQueryParameter(String var1);

   void addParsedBodyParam(String var1, String var2);

   Map<String, String[]> getParsedBodyParameterMap();

   String[] getBodyParameterValues(String var1);

   @Override
   String getBodyParameter(String var1);

   void addValidatedBodyParam(String var1, String var2);

   Map<String, String[]> getParsedParameterMap();

   void addValidatedParam(String var1, String var2);

   Map<String, List<UploadedFileItem>> getParsedUploadedFiles() throws GeneralException;

   void addParsedUploadedFile(String var1, UploadedFileItem var2);

   void addValidatedUploadedFile(String var1, UploadedFileItem var2);

   void setTraceId(String var1);

   void setClientId(String var1);

   String getParsedQueryString();

   boolean isQueryParamValidated(String var1);

   boolean isBodyParamValidated(String var1);
}
