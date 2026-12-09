package org.example.model.entity;

public record Employee(Integer id, String login, String password) {
    @Override
    public String toString() {
        return "Employee[id=" + id + ", login=" + login + "]";
    }
}
