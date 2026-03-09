package com.manageengine.ads.fw.common.workinghours;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class AdvancedWorkingHour {
   JSONArray workingHours;
   JSONArray workingDays;
   String name;
   String displayName;
   boolean isEnabled = true;
   boolean isDefault = false;
   protected static final Logger LOGGER = Logger.getLogger(AdvancedWorkingHour.class.getName());

   private AdvancedWorkingHour(JSONArray workingHours, JSONArray workingDays, String name, String displayName, boolean isEnabled, boolean isDefault) {
      this.workingHours = workingHours;
      this.workingDays = workingDays;
      if (name != null) {
         if (displayName != null) {
            this.displayName = displayName;
         } else {
            this.displayName = name;
         }

         name = name.replaceAll(" ", "_");
         this.name = name;
      }

      this.isEnabled = isEnabled;
      this.isDefault = isDefault;
   }

   public JSONArray getWorkingDays() {
      return this.workingDays;
   }

   public JSONArray getWorkingHours() {
      return this.workingHours;
   }

   public String getName() {
      return this.name;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public boolean isEnabled() {
      return this.isEnabled;
   }

   public boolean isDefault() {
      return this.isDefault;
   }

   @Override
   public String toString() {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("workingHours", this.workingHours);
      jsonObject.put("workingDays", this.workingDays);
      if (this.name != null) {
         jsonObject.put("name", this.name);
         jsonObject.put("displayName", this.displayName);
      }

      return jsonObject.toString();
   }

   public static class AdvancedWorkingHourBuilder {
      JSONArray workingHours;
      JSONArray workingDays;
      String name;
      String displayName;
      boolean isEnabled = true;
      boolean isDefault = false;
      boolean isOptimisationNeeded = false;

      public void setIsOptimisationNeeded(boolean isOptimisationNeeded) {
         this.isOptimisationNeeded = isOptimisationNeeded;
      }

      public JSONArray getWorkingHours() {
         return this.workingHours;
      }

      public void setWorkingHours(JSONArray workingHours) {
         this.workingHours = workingHours;
      }

      public JSONArray getWorkingDays() {
         return this.workingDays;
      }

      public void setWorkingDays(JSONArray workingDays) {
         this.workingDays = workingDays;
      }

      public String getName() {
         return this.name;
      }

      public void setName(String name) {
         this.name = name.replaceAll(" ", "_");
      }

      public String getDisplayName() {
         return this.displayName;
      }

      public void setDisplayName(String displayName) {
         this.displayName = displayName;
      }

      public boolean isEnabled() {
         return this.isEnabled;
      }

      public void setEnabled(boolean enabled) {
         this.isEnabled = enabled;
      }

      public boolean isDefault() {
         return this.isDefault;
      }

      public void setDefault(boolean aDefault) {
         this.isDefault = aDefault;
      }

      public AdvancedWorkingHour build() throws Exception {
         AdvancedWorkingHour advancedWorkingHour = null;
         this.preProcessWorkingHours();
         this.preProcessWorkingDays();
         return new AdvancedWorkingHour(this.workingHours, this.workingDays, this.name, this.displayName, this.isEnabled, this.isDefault);
      }

      private void preProcessWorkingHours() throws Exception {
         String workingHoursString = this.workingHours.toString().replaceAll(" ", "");
         this.workingHours = new JSONArray(workingHoursString);
         if (this.isOptimisationNeeded) {
            this.optimizeWorkingHours();
         }
      }

      private void optimizeWorkingHours() throws Exception {
         if (this.workingHours.length() > 1) {
            JSONArray hoursRanges = this.workingHours;
            this.workingHours = new JSONArray();
            int[][] arrayOfIntervals = new int[hoursRanges.length()][2];

            for (int i = 0; i < hoursRanges.length(); i++) {
               String[] ranges = hoursRanges.getString(i).split("-");
               arrayOfIntervals[i] = new int[]{Integer.parseInt(ranges[0]), Integer.parseInt(ranges[1])};
            }

            Deque<int[]> deque = new ArrayDeque<>();
            Arrays.sort(arrayOfIntervals, new Comparator<int[]>() {
               public int compare(int[] intervalRange1, int[] intervalRange2) {
                  return intervalRange1[0] - intervalRange2[0];
               }

               // $VF: synthetic method
               // $VF: bridge method
               @Override
               public int compare(Object var1, Object var2) {
                  return this.compare((int[])var1, (int[])var2);
               }
            });
            deque.push(arrayOfIntervals[0]);

            for (int i = 1; i < arrayOfIntervals.length; i++) {
               int[] top = deque.peek();
               if (top[1] < arrayOfIntervals[i][0]) {
                  deque.push(arrayOfIntervals[i]);
               } else if (top[1] < arrayOfIntervals[i][1]) {
                  top[1] = arrayOfIntervals[i][1];
                  deque.pop();
                  deque.push(top);
               }
            }

            while (!deque.isEmpty()) {
               int[] intervalRange = deque.pollLast();
               this.workingHours.put(intervalRange[0] + "-" + intervalRange[1]);
            }
         }
      }

      private void preProcessWorkingDays() {
         String workingDaysString = this.workingDays.toString().replaceAll(" ", "").replaceAll("\"", "");
         this.workingDays = new JSONArray(workingDaysString);
      }
   }
}
