package com.example.emb.service;

import com.example.emb.entity.Classtable;
import org.springframework.stereotype.Service;

import java.lang.reflect.Type;
import java.util.List;

@Service
public interface classService {
    void deleteClass(int classId);
}
