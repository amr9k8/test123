package com.manageengine.adssp.server.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import org.json.JSONObject;

public class PaginatedList<T> {
   public static final String TOTAL_PAGES = "TOTAL_PAGES";
   public static final String START_INDEX = "START_INDEX";
   public static final String END_INDEX = "END_INDEX";
   public static final String CURRENT_PAGE = "CURRENT_PAGE";
   public static final String TOTAL_RECORDS = "TOTAL_RECORDS";
   public static final String SHOW_NEXT = "SHOW_NEXT";
   public static final String SHOW_PREV = "SHOW_PREV";
   public static final String SHOW_END = "SHOW_END";
   public static final String SHOW_START = "SHOW_START";
   public static final String PAGE_SIZE = "PAGE_SIZE";
   private int pageSize;
   private List<T> originalList;
   private List<T> list;
   private int startIndex = 0;
   private int endIndex;
   private int totalPages;
   private int currentPage = 0;

   public PaginatedList(List<T> list, int pageSize) {
      this.list = this.originalList = list;
      if (pageSize > 0) {
         this.pageSize = pageSize;
      }

      if (list.size() > 0) {
         this.currentPage = 1;
      }

      this.calculatePages();
   }

   public PaginatedList(List<T> list) {
      this(list, 25);
   }

   private void calculatePages() {
      if (this.list.size() % this.pageSize == 0) {
         this.totalPages = this.list.size() / this.pageSize;
      } else {
         this.totalPages = this.list.size() / this.pageSize + 1;
      }

      this.calculateIndexes();
   }

   private void calculateIndexes() {
      this.startIndex = this.pageSize * (this.currentPage - 1);
      if (this.startIndex < 0) {
         this.startIndex = 0;
      }

      this.endIndex = this.startIndex + this.pageSize;
      if (this.endIndex > this.list.size()) {
         this.endIndex = this.list.size();
      }
   }

   public void searchList(T searchCriteria) {
      this.list = new ArrayList<>();
      Set<String> keys = new HashSet<>();
      if (searchCriteria instanceof Hashtable) {
         keys = ((Hashtable)searchCriteria).keySet();
      }

      for (T item : this.originalList) {
         if (item.equals(searchCriteria)) {
            this.list.add(item);
         } else if (item instanceof String && item.toString().contains(searchCriteria.toString().toLowerCase())) {
            this.list.add(item);
         } else if (item instanceof Hashtable) {
            boolean allConditionsSatisfied = true;
            Iterator var6 = keys.iterator();

            while (true) {
               if (var6.hasNext()) {
                  String key = (String)var6.next();
                  Object itemValue = ((Hashtable)item).get(key);
                  Object criteriaValue = ((Hashtable)searchCriteria).get(key);
                  if (itemValue == criteriaValue || itemValue.toString().toLowerCase().contains(criteriaValue.toString().toLowerCase())) {
                     continue;
                  }

                  allConditionsSatisfied = false;
               }

               if (allConditionsSatisfied) {
                  this.list.add(item);
               }
               break;
            }
         }
      }

      this.calculatePages();
   }

   public void searchList(T searchCriteria, Comparator<T> comparator) {
      this.list = new ArrayList<>();

      for (T item : this.originalList) {
         if (comparator.compare(searchCriteria, item) == 0) {
            this.list.add(item);
         }
      }

      this.calculatePages();
   }

   public void clearSearch() {
      this.list = this.originalList;
   }

   public void setPageSize(int pageSize) {
      if (pageSize >= 10 && this.pageSize != pageSize) {
         this.pageSize = pageSize;
         this.goFirstPage();
      }

      this.calculatePages();
   }

   public List<T> getListForCurrentPage() {
      return this.list.subList(this.startIndex, this.endIndex);
   }

   public int getTotalPages() {
      return this.totalPages;
   }

   public int getPageSize() {
      return this.pageSize;
   }

   public void navigateToPage(int pageNo) {
      if (pageNo < 1) {
         this.currentPage = 1;
      } else if (pageNo < this.totalPages) {
         this.currentPage = pageNo;
      } else {
         this.currentPage = this.totalPages;
      }

      this.calculateIndexes();
   }

   public void goPreviousPage() {
      if (this.currentPage > 1) {
         this.currentPage--;
      } else {
         this.currentPage = 1;
      }

      this.calculateIndexes();
   }

   public void goNextPage() {
      if (this.currentPage < this.totalPages) {
         this.currentPage++;
      } else {
         this.currentPage = this.totalPages;
      }

      this.calculateIndexes();
   }

   public void goLastPage() {
      this.currentPage = this.totalPages;
      this.calculateIndexes();
   }

   public void goFirstPage() {
      this.currentPage = 1;
      this.calculateIndexes();
   }

   public int getStartIndex() {
      return this.startIndex;
   }

   public int getEndIndex() {
      return this.endIndex;
   }

   public int getCurrentPage() {
      return this.currentPage;
   }

   public static JSONObject getNavigationParams(PaginatedList paginatedList) {
      JSONObject navigationParams = new JSONObject();

      try {
         navigationParams.put("START_INDEX", paginatedList.list.size() == 0 ? 0 : paginatedList.getStartIndex() + 1);
         navigationParams.put("END_INDEX", paginatedList.getEndIndex());
         navigationParams.put("CURRENT_PAGE", paginatedList.getCurrentPage());
         navigationParams.put("TOTAL_PAGES", paginatedList.getTotalPages());
         navigationParams.put("TOTAL_RECORDS", paginatedList.list.size());
         navigationParams.put("PAGE_SIZE", paginatedList.getPageSize());
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return navigationParams;
   }

   public static void doPaginate(PaginatedList paginatedList, JSONObject requestObject) {
      paginatedList.setPageSize(requestObject.optInt("PAGE_SIZE"));
      if (requestObject.optBoolean("SHOW_NEXT")) {
         paginatedList.goNextPage();
      } else if (requestObject.optBoolean("SHOW_PREV")) {
         paginatedList.goPreviousPage();
      } else if (requestObject.optBoolean("SHOW_END")) {
         paginatedList.goLastPage();
      } else if (requestObject.optBoolean("SHOW_START")) {
         paginatedList.goFirstPage();
      } else if (requestObject.has("CURRENT_PAGE")) {
         paginatedList.navigateToPage(requestObject.optInt("CURRENT_PAGE", 1));
      }
   }
}
