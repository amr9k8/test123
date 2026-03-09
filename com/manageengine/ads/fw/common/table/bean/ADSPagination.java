package com.manageengine.ads.fw.common.table.bean;

import com.adventnet.ds.query.Range;
import com.manageengine.ads.fw.common.exception.ADSException;
import com.manageengine.ads.fw.common.exception.ADSInternalError;

public class ADSPagination {
   private int startIndex;
   private Long totalObjects;
   private int limit;
   private ADSPagination.PaginationType type;
   private String cursor;
   private String nextCursor;

   public ADSPagination(int startIndex, int limit) {
      this(startIndex, limit, null);
   }

   public ADSPagination(int startIndex, int limit, Long totalObjects) {
      this.startIndex = startIndex;
      this.limit = limit;
      this.totalObjects = totalObjects;
      this.type = ADSPagination.PaginationType.OFFSET;
   }

   public ADSPagination(String cursor, int limit) {
      this.cursor = cursor;
      this.startIndex = 0;
      this.limit = limit;
      this.type = ADSPagination.PaginationType.CURSOR;
   }

   public int getStartIndex() {
      return this.startIndex;
   }

   public void setStartIndex(int startIndex) {
      if (this.type != ADSPagination.PaginationType.OFFSET) {
         throw new ADSException(ADSInternalError.UNSUPPORTED_OPERATION);
      } else {
         this.startIndex = startIndex;
      }
   }

   public Long getTotalObjects() {
      return this.totalObjects;
   }

   public void setTotalObjects(Long noOfObjects) {
      this.totalObjects = noOfObjects;
   }

   public int getLimit() {
      return this.limit;
   }

   public void setLimit(int limit) {
      this.limit = limit;
   }

   public Range getRange() {
      return new Range(this.startIndex, this.limit);
   }

   public Range getExtendedRange() {
      if (this.type != ADSPagination.PaginationType.CURSOR) {
         throw new ADSException(ADSInternalError.UNSUPPORTED_OPERATION);
      } else {
         return new Range(this.startIndex, this.limit + 1);
      }
   }

   public Long getEndIndex() {
      if (this.type != ADSPagination.PaginationType.OFFSET) {
         throw new ADSException(ADSInternalError.UNSUPPORTED_OPERATION);
      } else {
         Long endIndex = (long)this.startIndex + this.limit;
         return this.totalObjects != null && endIndex > this.totalObjects ? this.totalObjects : endIndex;
      }
   }

   public String getCursor() {
      if (this.type != ADSPagination.PaginationType.CURSOR) {
         throw new ADSException(ADSInternalError.UNSUPPORTED_OPERATION);
      } else {
         return this.cursor;
      }
   }

   public String getNextCursor() {
      if (this.type != ADSPagination.PaginationType.CURSOR) {
         throw new ADSException(ADSInternalError.UNSUPPORTED_OPERATION);
      } else {
         return this.nextCursor;
      }
   }

   public void setNextCursor(String nextCursor) {
      if (this.type != ADSPagination.PaginationType.CURSOR) {
         throw new ADSException(ADSInternalError.UNSUPPORTED_OPERATION);
      } else {
         this.nextCursor = nextCursor;
      }
   }

   public boolean isLast() {
      if (this.type == ADSPagination.PaginationType.CURSOR) {
         return this.nextCursor == null;
      } else if (this.type == ADSPagination.PaginationType.OFFSET) {
         return this.getEndIndex() >= this.getTotalObjects();
      } else {
         throw new ADSException(ADSInternalError.UNSUPPORTED_OPERATION);
      }
   }

   public ADSPagination.PaginationType getType() {
      return this.type;
   }

   public static enum PaginationType {
      CURSOR,
      OFFSET;
   }
}
