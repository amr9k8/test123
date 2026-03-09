package com.manageengine.ads.fw.common.api.rest.response;

import com.manageengine.ads.fw.common.exception.ADSError;
import com.manageengine.ads.fw.common.exception.ADSException;
import com.manageengine.ads.fw.common.exception.ADSInternalError;
import com.manageengine.ads.fw.common.table.bean.ADSPagination;
import com.manageengine.ads.fw.common.util.StringUtil;
import org.json.JSONArray;
import org.json.JSONObject;

public class APIResponseBuilder {
   public static APIResponse getInternalServerError(Throwable e) {
      return new APIResponseError(ADSInternalError.INTERNAL_ERROR);
   }

   public static APIResponse getErrorResponse(ADSException e) {
      return new APIResponseError(e.getErrorObj(), e.getDetailMessage());
   }

   public static APIResponse getTableResponse(JSONArray rows, ADSPagination pageData) {
      APIResponseSuccess<JSONArray> apiResponse = new APIResponseSuccess<>(rows);
      if (pageData == null) {
         return apiResponse;
      } else {
         if (pageData.getType() == ADSPagination.PaginationType.OFFSET) {
            apiResponse.addMetaData("start_index", pageData.getStartIndex());
            apiResponse.addMetaData("limit", pageData.getLimit());
            apiResponse.addMetaData("total_no_of_objects", pageData.getTotalObjects());
         } else if (pageData.getType() == ADSPagination.PaginationType.CURSOR) {
            apiResponse.addMetaData("next_cursor", StringUtil.encodeString(pageData.getNextCursor()));
            apiResponse.addMetaData("limit", pageData.getLimit());
            apiResponse.addMetaData("cursor", StringUtil.encodeString(pageData.getCursor()));
            apiResponse.addMetaData("is_last", pageData.isLast());
            apiResponse.addMetaData("total_no_of_objects", pageData.getTotalObjects());
         }

         return apiResponse;
      }
   }

   public static APIResponse getResourceResponse(JSONObject resource) {
      return new APIResponseSuccess<>(resource);
   }

   public static APIResponse getEmptyResponse() {
      return new APIResponseSuccess(204, null);
   }

   public static APIResponse getResourceCreationResponse(JSONObject resource) {
      APIResponse apiResponse = new APIResponseSuccess<>(resource);
      apiResponse.setStatus(201);
      return apiResponse;
   }

   public static APIResponse getResourceUpdateResponse(JSONObject resource) {
      return new APIResponseSuccess<>(resource);
   }

   public static APIResponse getBadRequestError(Object details) {
      return new APIResponseError(ADSError.BAD_REQUEST, details);
   }

   public static APIResponse getInvalidAuthTokenError() {
      return new APIResponseError(ADSError.UNAUTHORIZED, "ads.common.error.invalid_authtoken");
   }
}
