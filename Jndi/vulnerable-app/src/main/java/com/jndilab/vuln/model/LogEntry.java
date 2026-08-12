package com.jndilab.vuln.model;

public class LogEntry {
    private String level;
    private String message;
    private String source;

    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
