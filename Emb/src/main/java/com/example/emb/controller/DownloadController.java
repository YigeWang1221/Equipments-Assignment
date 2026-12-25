package com.example.emb.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.emb.entity.Classdstutable;
import com.example.emb.entity.Stuworktable;
import com.example.emb.entity.Worktable;
import com.example.emb.mapper.ClassdStutableMapper;
import com.example.emb.mapper.StuworktableMapper;
import com.example.emb.mapper.WorktableMapper;
import lombok.extern.java.Log;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.checkerframework.checker.units.qual.A;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
public class DownloadController {
    @Autowired
    WorktableMapper worktableMapper;
    @Autowired
    ClassdStutableMapper classdStutableMapper;
    @Autowired
    StuworktableMapper stuworktableMapper;




    @RequestMapping("/downloadExcel")
    public ResponseEntity<InputStreamResource> downloadExcel(int classId) throws IOException {
        String fileName = "classAllScores" + classId + "_" + UUID.randomUUID().toString() + ".xlsx";
        writeExcel(classId, fileName);

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"");
        FileInputStream fileInputStream = new FileInputStream(fileName);
        InputStreamResource resource = new InputStreamResource(fileInputStream);

        File fileToDelete = new File(fileName);
        if (fileToDelete.exists()) {
            fileToDelete.delete();
        }
        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(resource);

    }

    public void writeExcel(int classId,String fileName) throws IOException {
        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet(fileName);
        /**
         * 第一个标题行结束
         */
        //第一行，标题行
        Row headerRow = sheet.createRow(0);
        headerRow.createCell(0).setCellValue("学号");
        headerRow.createCell(1).setCellValue("姓名");

        //查出班级所有的作业
        QueryWrapper<Worktable> queryWrapper=new QueryWrapper<>();
        queryWrapper.eq("classid",classId);
        List<Worktable> WorkList =worktableMapper.selectList(queryWrapper);
        for (int i=0;i<WorkList.size();i++){
            headerRow.createCell(2+i).setCellValue(WorkList.get(i).getWorkname());
        }
        /**
         * 开始内容的拼凑
         */
        QueryWrapper<Classdstutable> queryWrapper1 =new QueryWrapper<>();
        queryWrapper1.eq("classId",classId);
        List<Classdstutable> classStuList = classdStutableMapper.selectList(queryWrapper1);
        //有多少学生就有多少+1行
        List<Row> RowSet = new ArrayList<>();
        for (int i=0;i<classStuList.size();i++){
            Row dataRow = sheet.createRow(i+1);
            RowSet.add(dataRow);
        }
        for (int i=0;i<RowSet.size();i++){
            Classdstutable classStu = classStuList.get(i);
            if(classStu.getGroupId()==null){
                //没有加入小组就pass
                continue;
            }
            int groupId = classStu.getGroupId();
            Long StuId = classStu.getStuId();
            Row dataRow = RowSet.get(i);
            //人员和学号的
            dataRow.createCell(0).setCellValue(classStu.getStuId());
            dataRow.createCell(1).setCellValue(classStu.getStuName());
            //开始加入成绩
            for (int j=0;j<WorkList.size();j++){
                Worktable worktableJ = WorkList.get(j);
                int workIdJ=worktableJ.getId();
                QueryWrapper<Stuworktable> queryWrapper2=new QueryWrapper<>();
                queryWrapper2.eq("workid",workIdJ)
                        .eq("groupid",groupId);
                Stuworktable stuworktable =stuworktableMapper.selectOne(queryWrapper2);
                if (stuworktable==null){
                    //如果该小组没有做这个作业，也pass
                    dataRow.createCell(j+2).setCellValue("/");
                    continue;
                }
                if(stuworktable.getMark() ==null){
                    dataRow.createCell(j+2).setCellValue("作业未批改");
                }
                else {
                    double score = stuworktable.getMark();
                    dataRow.createCell(j+2).setCellValue(score);
                }
            }
        }

        FileOutputStream fileOut = new FileOutputStream(fileName);
        workbook.write(fileOut);
        fileOut.close();
        workbook.close();
    }
}
