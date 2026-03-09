package com.zoho.update.state;

import com.adventnet.tools.update.UpdateManagerUtil;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StateKeeper {
   private static final Logger LOGGER = Logger.getLogger(StateKeeper.class.getName());
   private static Queue<State> upgradeStates = new ArrayDeque<>();

   public static void set(String stateName) {
      if (stateName != null && !stateName.trim().isEmpty()) {
         set(stateName, "true");
      } else {
         throw new NullPointerException("State name cannot be empty");
      }
   }

   public static void set(String stateName, String stateValue) {
      if (stateValue == null) {
         set(stateName);
      } else {
         set(stateName, stateValue, null);
      }
   }

   public static void set(String stateName, String stateValue, String description) {
      if (!isSet(stateName)) {
         upgradeStates.add(new State(stateName, stateValue, description, Thread.currentThread().getStackTrace()));
         LOGGER.info(stateName + " State is set");
      } else {
         LOGGER.info("State " + stateName + " is already set.");
      }
   }

   public static boolean isStatesSet() {
      return !upgradeStates.isEmpty();
   }

   public static boolean isSet(String stateName) {
      return getState(stateName) != null;
   }

   public static String getStateValue(String stateName) {
      return getState(stateName) != null ? getState(stateName).getStateValue() : "";
   }

   public static State getState(String stateName) {
      for (State state : upgradeStates) {
         if (state != null && state.getName().equalsIgnoreCase(stateName)) {
            return state;
         }
      }

      return null;
   }

   public static void reset() {
      upgradeStates.clear();
   }

   public static void writeToFile(String serializeFilePath) throws IOException {
      Path serializeFile = Paths.get(serializeFilePath);
      if (!serializeFile.toFile().getCanonicalPath().startsWith(Paths.get(UpdateManagerUtil.getHomeDirectory()).toFile().getCanonicalPath())) {
         throw new IllegalArgumentException("The migrationStates file doesn't starts with home path :: " + UpdateManagerUtil.getHomeDirectory());
      } else {
         if (Files.exists(serializeFile)) {
            LOGGER.log(Level.INFO, "Deleting the serializable file if not deleted already :: {0}", serializeFile.toFile().delete());
         }

         try (
            FileOutputStream fout = new FileOutputStream(serializeFile.toFile());
            ObjectOutputStream out = new ObjectOutputStream(fout);
         ) {
            out.writeObject(upgradeStates);
         }
      }
   }

   public static void loadFromFile(String filePath) throws IOException {
      if (Files.exists(Paths.get(filePath))) {
         try (
            FileInputStream fileInput = new FileInputStream(Paths.get(filePath).toFile());
            ObjectInputStream input = new ObjectInputStream(fileInput);
         ) {
            upgradeStates = (Queue<State>)input.readObject();
         } catch (ClassNotFoundException var33) {
            throw new IOException(var33);
         }
      }
   }
}
