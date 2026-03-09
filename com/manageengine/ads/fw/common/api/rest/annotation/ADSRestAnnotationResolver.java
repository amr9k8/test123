package com.manageengine.ads.fw.common.api.rest.annotation;

import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.UploadedFileItem;
import com.manageengine.ads.fw.common.api.rest.ADSRestConstants;
import com.manageengine.ads.fw.common.api.rest.RestUtil;
import com.manageengine.ads.fw.common.exception.ADSError;
import com.manageengine.ads.fw.common.exception.ADSException;
import com.manageengine.ads.fw.common.exception.ADSInternalError;
import com.manageengine.ads.fw.common.table.bean.ADSPagination;
import com.manageengine.ads.fw.common.table.bean.ADSSortObjectList;
import com.manageengine.ads.fw.common.util.ConvertUtils;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.io.File;
import java.lang.annotation.Annotation;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;

public class ADSRestAnnotationResolver implements RestAnnotationResolver {
   public static volatile ADSRestAnnotationResolver instance;

   public static synchronized ADSRestAnnotationResolver getInstance() {
      if (instance == null) {
         instance = new ADSRestAnnotationResolver();
      }

      return instance;
   }

   @Override
   public Object getParameterValue(HttpServletRequest request, Annotation annotation, Class<?> paramDataType) {
      Object parameter;
      if (annotation instanceof HttpRequest) {
         parameter = request;
      } else if (annotation instanceof QueryParam) {
         parameter = this.getQueryParam(request, (QueryParam)annotation, paramDataType);
      } else if (annotation instanceof PathParam) {
         parameter = this.getPathParam(request, (PathParam)annotation, paramDataType);
      } else if (annotation instanceof RequestBody) {
         parameter = getRequestBody(request, (RequestBody)annotation, paramDataType);
      } else if (annotation instanceof RequestHeader) {
         parameter = this.getRequestHeader(request, (RequestHeader)annotation, paramDataType);
      } else if (annotation instanceof RequestCookie) {
         parameter = this.getCookie(request, (RequestCookie)annotation, paramDataType);
      } else if (annotation instanceof Pagination) {
         parameter = this.getPagination(request, (Pagination)annotation, paramDataType);
      } else if (annotation instanceof Sort) {
         parameter = this.getSortObject(request, (Sort)annotation, paramDataType);
      } else {
         if (!(annotation instanceof FormParam)) {
            try {
               RestAnnotationResolver productResolver = ObjectFactory.getInstance().getRestAPIAdapterImpl().getRestAnnotationResolver();
               if (productResolver != null) {
                  return productResolver.getParameterValue(request, annotation, paramDataType);
               }

               throw new ADSException(ADSInternalError.CLASS_NOT_FOUND, "Annotation Not impletmented");
            } catch (ADSException var6) {
               throw var6;
            } catch (Exception var7) {
               throw new ADSException(ADSInternalError.INTERNAL_ERROR, var7);
            }
         }

         parameter = this.getFormParam(request, (FormParam)annotation, paramDataType);
      }

      return parameter;
   }

   private Object getQueryParam(HttpServletRequest request, QueryParam queryParam, Class<?> returnDataType) {
      return ConvertUtils.stringToDataType(request.getParameter(queryParam.value()), returnDataType);
   }

   private Object getPathParam(HttpServletRequest request, PathParam pathParam, Class<?> returnDataType) {
      HashMap<String, String> pathResourceLocators = RestUtil.getPathResourceLocators(request);
      return ConvertUtils.stringToDataType(pathResourceLocators.get(pathParam.value()), returnDataType);
   }

   private static Object getRequestBody(HttpServletRequest request, RequestBody requestBody, Class<?> returnDataType) {
      ADSRestConstants.ContentType contentType = requestBody.contentType();
      String requestContentType = request.getContentType();
      if (requestContentType != null && requestContentType.contains(contentType.getValue())) {
         String contentLength = request.getHeader("Content-Length");
         if (contentLength == null) {
            throw new ADSException(ADSError.LENGTH_REQUIRED);
         } else {
            switch (contentType) {
               case JSON:
                  Object bodyJSON = RestUtil.getRequestBodyAsJSON(request);
                  return ConvertUtils.jsonToBean(bodyJSON, returnDataType);
               case PLAIN_TEXT:
                  String bodyString = RestUtil.getRequestBodyAsString(request);
                  return ConvertUtils.stringToDataType(bodyString, returnDataType);
               case MULTI_PART_FORM:
               case FORM:
                  return RestUtil.getFormData(request);
               default:
                  throw new ADSException(ADSError.UNSUPPORTED_MEDIA_TYPE);
            }
         }
      } else {
         throw new ADSException(ADSError.UNSUPPORTED_MEDIA_TYPE);
      }
   }

   private Object getRequestHeader(HttpServletRequest request, RequestHeader reqHeader, Class<?> returnDataType) {
      return ConvertUtils.stringToDataType(request.getHeader(reqHeader.value()), returnDataType);
   }

   private Object getCookie(HttpServletRequest request, RequestCookie cookie, Class<?> returnDataType) {
      Cookie[] reqCookies = request.getCookies();
      String cookieName = cookie.name();

      for (Cookie reqCookie : reqCookies) {
         if (cookieName.equals(reqCookie.getName())) {
            return reqCookie;
         }
      }

      return null;
   }

   private Object getPagination(HttpServletRequest request, Pagination annotation, Class<?> paramDataType) {
      if (!ADSPagination.class.equals(paramDataType)) {
         throw new ADSException(ADSInternalError.UNSUPPORTED_DATA_TYPE_CONVERSION);
      } else {
         Integer offset = ConvertUtils.getInteger(request.getParameter("from"));
         String cursor = StringUtil.decodeString(request.getParameter("cursor"));
         Integer limit = ConvertUtils.getInteger(request.getParameter("limit"));
         Integer maxLimit = annotation.maxLimit();
         Integer defaultLimit = annotation.defaultLimit();
         defaultLimit = defaultLimit == -1 ? maxLimit : defaultLimit;
         limit = limit != null && limit <= maxLimit && limit >= 1 ? limit : defaultLimit;
         switch (annotation.value()) {
            case CURSOR:
               return new ADSPagination(cursor, limit);
            case OFFSET:
            default:
               offset = offset != null && offset >= 1 ? offset : 1;
               return new ADSPagination(offset, limit);
         }
      }
   }

   private Object getSortObject(HttpServletRequest request, Sort annotation, Class<?> paramDataType) {
      if (!ADSSortObjectList.class.equals(paramDataType)) {
         throw new ADSException(ADSInternalError.UNSUPPORTED_DATA_TYPE_CONVERSION);
      } else {
         ADSSortObjectList sortList = new ADSSortObjectList();
         String sortString = request.getParameter("sort");
         if (sortString == null) {
            return sortList;
         } else {
            for (String sortField : sortString.split(",")) {
               Boolean isAsc = true;
               if (sortField.charAt(0) == '-') {
                  sortField = sortField.substring(1);
                  isAsc = false;
               }

               if (sortField == null || sortField.length() == 0) {
                  throw new ADSException(ADSError.BAD_REQUEST, "ads.restapi.error.invalid_sort_field");
               }

               sortList.add(sortField, isAsc);
            }

            return sortList;
         }
      }
   }

   private Object getFormParam(HttpServletRequest request, FormParam formParam, Class<?> paramDataType) {
      FormParam.Type type = formParam.type();
      String key = formParam.name();
      if (type.equals(FormParam.Type.TEXT)) {
         String value = request.getParameter(key);
         return Objects.isNull(value) ? null : ConvertUtils.stringToDataType(value, paramDataType);
      } else {
         SecurityRequestWrapper securityRequestWrapper = (SecurityRequestWrapper)request;
         List<UploadedFileItem> fileItems = securityRequestWrapper.getMultipartParameters(key);
         if (Objects.isNull(fileItems) || fileItems.isEmpty()) {
            return null;
         } else if (type.equals(FormParam.Type.FILE)) {
            if (paramDataType.isArray()) {
               if (paramDataType.equals(UploadedFileItem[].class)) {
                  return fileItems.toArray(new UploadedFileItem[0]);
               } else if (paramDataType.equals(File[].class)) {
                  return fileItems.stream().map(UploadedFileItem::getUploadedFile).toArray(File[]::new);
               } else {
                  throw new ADSException(ADSInternalError.UNSUPPORTED_DATA_TYPE_CONVERSION, "Unsupported data type for file upload");
               }
            } else if (paramDataType.equals(UploadedFileItem.class)) {
               return fileItems.get(0);
            } else if (paramDataType.equals(File.class)) {
               return fileItems.get(0).getUploadedFile();
            } else {
               throw new ADSException(ADSInternalError.UNSUPPORTED_DATA_TYPE_CONVERSION, "Unsupported data type for file upload");
            }
         } else if (type.equals(FormParam.Type.FILE_NAME)) {
            return fileItems.get(0).getFileName();
         } else if (type.equals(FormParam.Type.FILE_SIZE)) {
            return fileItems.get(0).getFileSize();
         } else {
            throw new ADSException(ADSInternalError.UNSUPPORTED_DATA_TYPE_CONVERSION);
         }
      }
   }
}
