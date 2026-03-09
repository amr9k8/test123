package com.manageengine.adssp.server.passwordpolicy;

import java.io.File;
import java.util.HashMap;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.json.JSONObject;

public class DictionaryWordFinder {
   private static volatile DictionaryWordFinder instance = null;
   private static HashMap sessionIdExecMap = new HashMap();
   public static final Integer MIN_WORD_LENGTH_FOR_DICT_CHECK = 5;

   public static DictionaryWordFinder getInstance() {
      if (instance == null) {
         synchronized (DictionaryWordFinder.class) {
            if (instance == null) {
               instance = new DictionaryWordFinder();
            }
         }
      }

      return instance;
   }

   public static Boolean isDictionaryWordMatched(String pwd, JSONObject fields, String sessionId) throws Exception {
      if (pwd.length() < MIN_WORD_LENGTH_FOR_DICT_CHECK) {
         fields.put("matchedDicWord", "");
         return false;
      } else {
         Boolean result = false;
         String matchedWord = "";
         String dictFiles = fields.optString("DICTIONARY_Custom", null);
         String dictWordContains = fields.optString("DICT_WORDS_CONTAINS_Custom", null);
         String[] dictFilesArray = dictFiles.split(",");
         if (dictFiles.equals("-1")) {
            return false;
         } else {
            if (sessionIdExecMap.get(sessionId) != null) {
               ExecutorService executor = (ExecutorService)sessionIdExecMap.get(sessionId);
               executor.shutdownNow();
               sessionIdExecMap.remove(sessionId);
            }

            ExecutorService executor = Executors.newFixedThreadPool(dictFilesArray.length);
            CompletionService<String> completionService = new ExecutorCompletionService<>(executor);
            sessionIdExecMap.put(sessionId, executor);

            for (String dictFile : dictFilesArray) {
               String dictDir = System.getProperty("user.dir")
                  + File.separator
                  + ".."
                  + File.separator
                  + "webapps"
                  + File.separator
                  + "adssp"
                  + File.separator
                  + "resources"
                  + File.separator
                  + "dictionaries"
                  + File.separator;
               String fileName = dictDir + dictFile;
               DictionarySearch dictSearch = new DictionarySearch(fileName, dictWordContains, pwd, sessionId);
               completionService.submit(dictSearch);
            }

            for (int i = 0; i < dictFilesArray.length; i++) {
               try {
                  Future<String> resultValue = completionService.take();
                  String tempMatchedWord = resultValue.get();
                  if (tempMatchedWord != null && !"".equals(tempMatchedWord)) {
                     result = true;
                     matchedWord = tempMatchedWord;
                     break;
                  }
               } catch (InterruptedException var17) {
                  var17.printStackTrace();
               } catch (ExecutionException var18) {
                  var18.printStackTrace();
               }
            }

            if (result) {
               executor.shutdownNow();
            } else {
               executor.shutdown();
            }

            if (sessionIdExecMap.get(sessionId) != null) {
               sessionIdExecMap.remove(sessionId);
            }

            fields.put("matchedDicWord", matchedWord);
            return result;
         }
      }
   }
}
