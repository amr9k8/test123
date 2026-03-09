package com.manageengine.ads.fw.common.incident;

import org.apache.http.Header;
import org.json.JSONException;
import org.json.JSONObject;

public class IncidentTicketResponse {
   private boolean status;
   private Header[] responseHeaders;
   private String response;
   private JSONObject responseJSON = new JSONObject();
   private String error;
   private String ticketID;
   private int statusCode;
   private String contentType;

   public boolean getStatus() {
      return this.status;
   }

   public void setStatus(boolean status) {
      this.status = status;
   }

   public void setResponseHeaders(Header[] responseHeaders) {
      this.responseHeaders = responseHeaders;
   }

   public Header[] getResponseHeaders() {
      return this.responseHeaders;
   }

   public String getResponse() {
      return this.response;
   }

   public void setResponse(String response) {
      this.response = response;
   }

   public JSONObject getResponseJSON() {
      return this.responseJSON;
   }

   public void setResponseJSON(JSONObject responseJSON) {
      this.responseJSON = responseJSON;
   }

   public void parseResponseJSON() throws JSONException {
      this.responseJSON = new JSONObject(this.response);
   }

   public String getError() {
      return this.error;
   }

   public void setError(String error) {
      this.error = error;
   }

   public String getTicketID() {
      return this.ticketID;
   }

   public void setTicketID(String ticketID) {
      this.ticketID = ticketID;
   }

   public int getStatusCode() {
      return this.statusCode;
   }

   public void setStatusCode(int statusCode) {
      this.statusCode = statusCode;
   }

   public String getContentType() {
      return this.contentType;
   }

   public void setContentType(String contentType) {
      this.contentType = contentType;
   }
}
