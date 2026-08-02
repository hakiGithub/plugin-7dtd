package com.gameplatform.plugin.sdtd.util;

import com.gameplatform.plugin.sdtd.extension.SdtdServerConfigSpec;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 七日杀 serverconfig.xml 解析/生成工具。
 * <p>
 * 7dtd 的 serverconfig.xml 采用固定格式:
 * <pre>
 * &lt;?xml version="1.0"?&gt;
 * &lt;ServerSettings&gt;
 *   &lt;property name="ServerName" value="My Server"/&gt;
 *   ...
 * &lt;/ServerSettings&gt;
 * </pre>
 * 本工具负责:
 * <ul>
 *   <li>{@link #parseXml(String)} - 解析为 propertyName → value 的 Map</li>
 *   <li>{@link #buildXml(Map)} - 由 Map 生成上述格式 XML</li>
 *   <li>{@link #toSpec(Map)} / {@link #fromSpec(SdtdServerConfigSpec)} - 与 {@link SdtdServerConfigSpec} 互转</li>
 *   <li>{@link #mergeSpecIntoRaw(Map, SdtdServerConfigSpec)} - 将 Spec typed 字段覆盖写回 raw Map</li>
 * </ul>
 * </p>
 * <p>
 * 映射表(7dtd property name ↔ Spec 字段)集中维护,新增字段只需在此扩展。
 * 未映射的 property 始终保留在 rawProperties 中,apply 时原样回写。
 * </p>
 */
public final class SdtdServerConfigXml {

    /** 7dtd serverconfig.xml 根元素名 */
    public static final String ROOT_TAG = "ServerSettings";

    private SdtdServerConfigXml() {
    }

    // ============= parse / build =============

    public static Map<String, String> parseXml(String xml) {
        Map<String, String> props = new LinkedHashMap<>();
        if (xml == null || xml.isBlank()) {
            return props;
        }
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            dbf.setNamespaceAware(false);
            DocumentBuilder db = dbf.newDocumentBuilder();
            Document doc = db.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
            NodeList nodes = doc.getElementsByTagName("property");
            for (int i = 0; i < nodes.getLength(); i++) {
                Element el = (Element) nodes.item(i);
                String name = el.getAttribute("name");
                String value = el.getAttribute("value");
                if (name != null && !name.isEmpty()) {
                    props.put(name, value == null ? "" : value);
                }
            }
            return props;
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to parse serverconfig.xml: " + e.getMessage(), e);
        }
    }

    public static String buildXml(Map<String, String> props) {
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            DocumentBuilder db = dbf.newDocumentBuilder();
            Document doc = db.newDocument();
            Element root = doc.createElement(ROOT_TAG);
            doc.appendChild(root);
            // LinkedHashMap 保证顺序稳定
            for (Map.Entry<String, String> entry : props.entrySet()) {
                Element prop = doc.createElement("property");
                prop.setAttribute("name", entry.getKey());
                prop.setAttribute("value", entry.getValue() == null ? "" : entry.getValue());
                root.appendChild(prop);
            }
            TransformerFactory tf = TransformerFactory.newInstance();
            Transformer transformer = tf.newTransformer();
            transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            transformer.setOutputProperty(OutputKeys.INDENT, "yes");
            transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            StringWriter sw = new StringWriter();
            transformer.transform(new DOMSource(doc), new StreamResult(sw));
            return sw.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to build serverconfig.xml: " + e.getMessage(), e);
        }
    }

    // ============= spec <-> raw =============

    public static SdtdServerConfigSpec toSpec(Map<String, String> raw) {
        SdtdServerConfigSpec spec = new SdtdServerConfigSpec();
        spec.setServerName(raw.get("ServerName"));
        spec.setServerPassword(raw.get("ServerPassword"));
        spec.setServerPort(parseIntOrNull(raw.get("ServerPort")));
        spec.setWebDashboardEnabled(parseBooleanOrNull(raw.get("WebDashboardEnabled")));
        spec.setMaxPlayers(parseIntOrNull(raw.get("ServerMaxPlayerCount")));
        spec.setGameWorld(raw.get("GameWorld"));
        spec.setGameName(raw.get("GameName"));
        spec.setGameMode(raw.get("GameMode"));
        spec.setDifficulty(parseIntOrNull(raw.get("GameDifficulty")));
        spec.setDayNightLength(parseIntOrNull(raw.get("DayNightLength")));
        spec.setZombiesRun(parseIntOrNull(raw.get("ZombiesRun")));
        spec.setEnemySenseRange(parseDoubleOrNull(raw.get("EnemySenseRange")));
        // 保留全量原始属性(含未映射项)
        spec.setRawProperties(new LinkedHashMap<>(raw));
        return spec;
    }

    public static Map<String, String> fromSpec(SdtdServerConfigSpec spec) {
        Map<String, String> raw = new LinkedHashMap<>();
        putIfNotNull(raw, "ServerName", spec.getServerName());
        putIfNotNull(raw, "ServerPassword", spec.getServerPassword());
        putInt(raw, "ServerPort", spec.getServerPort());
        putBool(raw, "WebDashboardEnabled", spec.getWebDashboardEnabled());
        putInt(raw, "ServerMaxPlayerCount", spec.getMaxPlayers());
        putIfNotNull(raw, "GameWorld", spec.getGameWorld());
        putIfNotNull(raw, "GameName", spec.getGameName());
        putIfNotNull(raw, "GameMode", spec.getGameMode());
        putInt(raw, "GameDifficulty", spec.getDifficulty());
        putInt(raw, "DayNightLength", spec.getDayNightLength());
        putInt(raw, "ZombiesRun", spec.getZombiesRun());
        putDouble(raw, "EnemySenseRange", spec.getEnemySenseRange());
        return raw;
    }

    /**
     * 将 Spec 的 typed 字段覆盖回 raw Map(用于 apply 时保留未知属性)。
     * 仅覆盖 Spec 中非 null 的字段;Spec 未设置的字段保持 raw 原值。
     */
    public static Map<String, String> mergeSpecIntoRaw(Map<String, String> raw, SdtdServerConfigSpec spec) {
        Map<String, String> merged = new LinkedHashMap<>(raw);
        if (spec.getServerName() != null) merged.put("ServerName", spec.getServerName());
        if (spec.getServerPassword() != null) merged.put("ServerPassword", spec.getServerPassword());
        if (spec.getServerPort() != null) merged.put("ServerPort", String.valueOf(spec.getServerPort()));
        if (spec.getWebDashboardEnabled() != null)
            merged.put("WebDashboardEnabled", spec.getWebDashboardEnabled() ? "true" : "false");
        if (spec.getMaxPlayers() != null) merged.put("ServerMaxPlayerCount", String.valueOf(spec.getMaxPlayers()));
        if (spec.getGameWorld() != null) merged.put("GameWorld", spec.getGameWorld());
        if (spec.getGameName() != null) merged.put("GameName", spec.getGameName());
        if (spec.getGameMode() != null) merged.put("GameMode", spec.getGameMode());
        if (spec.getDifficulty() != null) merged.put("GameDifficulty", String.valueOf(spec.getDifficulty()));
        if (spec.getDayNightLength() != null) merged.put("DayNightLength", String.valueOf(spec.getDayNightLength()));
        if (spec.getZombiesRun() != null) merged.put("ZombiesRun", String.valueOf(spec.getZombiesRun()));
        if (spec.getEnemySenseRange() != null)
            merged.put("EnemySenseRange", String.valueOf(spec.getEnemySenseRange()));
        return merged;
    }

    // ============= helpers =============

    private static void putIfNotNull(Map<String, String> raw, String key, Object value) {
        if (value != null) raw.put(key, String.valueOf(value));
    }

    private static void putInt(Map<String, String> raw, String key, Integer value) {
        if (value != null) raw.put(key, String.valueOf(value));
    }

    private static void putDouble(Map<String, String> raw, String key, Double value) {
        if (value != null) raw.put(key, String.valueOf(value));
    }

    private static void putBool(Map<String, String> raw, String key, Boolean value) {
        if (value != null) raw.put(key, value ? "true" : "false");
    }

    private static Integer parseIntOrNull(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Double parseDoubleOrNull(String s) {
        if (s == null || s.isBlank()) return null;
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Boolean parseBooleanOrNull(String s) {
        if (s == null || s.isBlank()) return null;
        String t = s.trim().toLowerCase();
        if ("true".equals(t) || "1".equals(t) || "yes".equals(t)) return Boolean.TRUE;
        if ("false".equals(t) || "0".equals(t) || "no".equals(t)) return Boolean.FALSE;
        return null;
    }
}
