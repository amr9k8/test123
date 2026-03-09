package com.manageengine.ads.fw.common.db.datasource;

import com.adventnet.ds.query.Column;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;
import org.json.JSONArray;

public class KeyBasedSearchResult {
   private KeyBasedSearchResult.ResultObject results;
   private LinkedList<HashMap<Column, Object>> resultList = null;
   private JSONArray resultArrayForClient = null;

   public static KeyBasedSearchResult getEmptyResultSet() {
      KeyBasedSearchResult result = new KeyBasedSearchResult();
      result.setResultList(new LinkedList<>());
      return result;
   }

   private KeyBasedSearchResult() {
      this.results = new KeyBasedSearchResult.ResultObject();
   }

   public KeyBasedSearchResult(List resultStrings, long totalCount) {
      this.results = new KeyBasedSearchResult.ResultObject(resultStrings, totalCount);
   }

   public void setResultList(LinkedList<HashMap<Column, Object>> tableData) {
      this.resultList = Objects.requireNonNull(tableData);
   }

   public JSONArray getResultArrayForClient() {
      return this.resultArrayForClient;
   }

   public void setResultArrayForClient(JSONArray arrayForClient) {
      this.resultArrayForClient = arrayForClient;
   }

   public LinkedList<HashMap<Column, Object>> getResultList() {
      return this.resultList;
   }

   public long getTotalCount() {
      return this.results.getTotalCount();
   }

   public boolean isEmpty() {
      return this.results.getResults().isEmpty();
   }

   public boolean isDBResultEmpty() {
      return this.results.totalCount == 0L;
   }

   public List<String> getSearchedList() {
      return this.results.getResults();
   }

   class ResultObject {
      private List<String> resultStrings;
      private long totalCount;

      ResultObject() {
         this.resultStrings = new ArrayList<>();
         this.totalCount = 0L;
      }

      ResultObject(List resultStrings, long totalCount) {
         this.resultStrings = Objects.requireNonNull(resultStrings);
         this.totalCount = totalCount;
      }

      List<String> getResults() {
         return this.resultStrings;
      }

      long getTotalCount() {
         return this.totalCount;
      }
   }
}
