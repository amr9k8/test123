package com.zoho.waf.agent.http.api.record;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class SampleHttpAPIResponse {
   private static final String RESPONE_MESSAGE = "RESPONSE_MESSAGE";
   private static final String RESPONSE_CODE = "RESPONSE_CODE";
   private static final String RESPONSE_CONTENT_TYPE = "RESPONSE_CONTENT_TYPE";
   private static final String RESPONSE_BODY = "RESPONSE_BODY";
   private String responseMessage;
   private int responseCode;
   private String responseBody;
   private int responseContentType;

   public SampleHttpAPIResponse(int responseCode, String responseMessage, String responseBody, int contentType, long timeTaken) {
      this.responseCode = responseCode;
      this.responseMessage = responseMessage;
      this.responseBody = responseBody;
      this.responseContentType = contentType;
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("RESPONSE_CODE", this.responseCode);
      data.put("RESPONSE_MESSAGE", this.responseMessage);
      data.put("RESPONSE_CONTENT_TYPE", this.responseContentType);
      data.put("RESPONSE_BODY", this.responseBody);
      return data;
   }
}
