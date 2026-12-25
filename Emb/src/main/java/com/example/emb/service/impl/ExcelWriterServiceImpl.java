//package com.example.emb.service.impl;
//
//import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
//import com.example.emb.entity.Worktable;
//import com.example.emb.mapper.WorktableMapper;
//import org.apache.poi.ss.usermodel.*;
//import org.apache.poi.xssf.usermodel.XSSFWorkbook;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.stereotype.Component;
//import org.springframework.stereotype.Service;
//
//import java.io.FileOutputStream;
//import java.io.IOException;
//import java.util.List;
//
//@Component
//@Service
//public class ExcelWriterServiceImpl {
//    @Autowired
//    WorktableMapper worktableMapper;
//
//    public void writeExcel(int classId) throws IOException {
//        Workbook workbook = new XSSFWorkbook();
//        Sheet sheet = workbook.createSheet("班级作业成绩总合");
//
//        //第一行，标题行
//        Row headerRow = sheet.createRow(0);
//        headerRow.createCell(0).setCellValue("学号");
//        headerRow.createCell(1).setCellValue("姓名");
//
//        //查出班级所有的作业
//        QueryWrapper<Worktable>queryWrapper=new QueryWrapper<>();
//        queryWrapper.eq("classid",classId);
//        List<Worktable> WorkList =worktableMapper.selectList(queryWrapper);
//        for (int i=0;i<WorkList.size();i++){
//            headerRow.createCell(2+i).setCellValue(WorkList.get(i).getWorkname());
//        }
//
//        Row dataRow = sheet.createRow(1);
//        dataRow.createCell(0).setCellValue("Data 1");
//        dataRow.createCell(1).setCellValue("Data 2");
//        dataRow.createCell(2).setCellValue("Data 3");
//
//        FileOutputStream fileOut = new FileOutputStream("example.xlsx");
//        workbook.write(fileOut);
//        fileOut.close();
//        workbook.close();
//    }
//}
//
