package com.zoho.waf.util;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.Map;
import org.json.JSONException;
import org.yaml.snakeyaml.Yaml;

public class YamlUtil {
   public static Map<String, Object> parseYamlDoc(String path) throws FileNotFoundException, JSONException {
      File file = new File(path);
      return !file.exists() ? null : parseYamlDoc(new FileInputStream(file));
   }

   public static Map<String, Object> parseYamlDoc(InputStream inputStream) {
      Yaml yaml = new Yaml();
      return (Map<String, Object>)yaml.load(inputStream);
   }

   public static Iterable<Object> parseYamlDocs(String path) throws FileNotFoundException, JSONException {
      File file = new File(path);
      return !file.exists() ? null : parseYamlDocs(new FileInputStream(file));
   }

   public static Iterable<Object> parseYamlDocs(InputStream inputStream) {
      Yaml yaml = new Yaml();
      return yaml.loadAll(inputStream);
   }

   public static Map parseYAML(File fileName) throws Exception {
      return parseYAML(new FileInputStream(fileName));
   }

   public static Map parseYAML(InputStream io) {
      Map var3;
      try {
         Yaml parser = new Yaml();
         Map map = (Map)parser.load(io);
         var3 = map;
      } finally {
         IOUtil.closeSilently(io);
      }

      return var3;
   }
}
