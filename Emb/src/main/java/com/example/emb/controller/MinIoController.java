package com.example.emb.controller;

import java.io.File;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.example.emb.until.JsonResult;
import com.example.emb.until.MultipartFileSender;
import io.minio.*;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.apache.tomcat.util.http.fileupload.IOUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import springfox.documentation.spring.web.json.Json;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@Api(tags = "上传的操作，只要是上传都要放在这里进行得到url之后进行其他的操作")
@RequestMapping("/upload")
public class MinIoController {

    static final Logger log = LoggerFactory.getLogger(MinIoController.class);

    // 日期格式化
    static final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("/yyy/MM/dd/");

    // 资源的 访问 URL
    @Value("${minio.base-url}")
    private String baseUrl;

    // API 端点
    @Value("${minio.endpoint}")
    private String endpoint;

    // Bucket 存储桶
    @Value("${minio.bucketImg}")
    private String bucketImg;

    @Value("${minio.bucketVideo}")
    private String bucketVideo;

    @Value("${minio.bucketZip}")
    private String bucketZip;

    // Acess Key
    @Value("${minio.access-key}")
    private String accessKey;

    // Secret Key
    @Value("${minio.secret-key}")
    private String secretKey;

    /**
     * 上传文件到 Minio 服务器，返回访问地址
     *
     * @param file
     * @return
     * @throws Exception
     */
    @ApiOperation("文件的上传都放在这里，会返回一个存储的url，在浏览器上可以直接打开,没有删除，直接修改上传到元素中的url")
    @PostMapping(path = "/Img", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<String> upload(@RequestParam("file") MultipartFile file) throws Exception {
        // 文件大小
        long size = file.getSize();
        if (size == 0) {
            return ResponseEntity.badRequest().body("禁止上传空文件");
        }
        // 文件名称
        String fileName = file.getOriginalFilename();
        // 文件后缀
        String ext = "";
        int index = fileName.lastIndexOf(".");
        if (index == -1) {
            return ResponseEntity.badRequest().body("禁止上传无后缀的文件");
        }
        String name =fileName.substring(0,index);
        ext = fileName.substring(index);
        log.info("ext: {}", ext);
        // 文件类型
        String contentType = file.getContentType();
        if (contentType == null) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
//        String encodedName = URLEncoder.encode(name, StandardCharsets.UTF_8.toString());

        // 根据日期打散目录，使用 UUID 重命名文件
        String filePath = formatter.format(LocalDate.now()) +name+
                UUID.randomUUID().toString().replace("-", "") + ext;


        log.info("文件名称：{}", name);
        log.info("文件大小：{}", size);
        log.info("文件类型：{}", contentType);
        log.info("文件路径：{}", filePath);

        // 实例化客户端
        MinioClient client = MinioClient.builder()
                .endpoint(this.endpoint)
                .credentials(this.accessKey, this.secretKey)
                .build();


        // 上传文件到客户端
        try (InputStream inputStream = file.getInputStream()) {
            client.putObject(PutObjectArgs.builder()
                    .bucket(this.bucketImg)        // 指定 Bucket
                    .contentType(contentType)    // 指定 Content Type
                    .object(filePath)            // 指定文件的路径
                    .stream(inputStream, size, -1) // 文件的 Inputstream 流
                    .build());
        }

        filePath=new String(filePath.getBytes("UTF-8"),"ISO-8859-1");
        // 返回最终的访问路径
        return ResponseEntity.ok(this.baseUrl + this.bucketImg + filePath);
    }

    @ApiOperation("视频文件的上传都放在这里，会返回一个存储的url，在浏览器上可以直接打开,没有删除，直接修改上传到元素中的url")
    @PostMapping(path = "/Video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<String> uploadVideo(@RequestParam("file") MultipartFile file) throws Exception {
        // 文件大小
        long size = file.getSize();
        if (size == 0) {
            return ResponseEntity.badRequest().body("禁止上传空文件");
        }
        // 文件名称
        String fileName = file.getOriginalFilename();
        // 文件后缀
        String ext = "";
        int index = fileName.lastIndexOf(".");
        if (index == -1) {
            return ResponseEntity.badRequest().body("禁止上传无后缀的文件");
        }
        ext = fileName.substring(index);
        // 文件类型
        String contentType = file.getContentType();
        if (contentType == null) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
        // 根据日期打散目录，使用 UUID 重命名文件
        String filePath = formatter.format(LocalDate.now()) +
                UUID.randomUUID().toString().replace("-", "") +
                ext;
        log.info("文件名称：{}", fileName);
        log.info("文件大小：{}", size);
        log.info("文件类型：{}", contentType);
        log.info("文件路径：{}", filePath);
        // 实例化客户端
        MinioClient client = MinioClient.builder()
                .endpoint(this.endpoint)
                .credentials(this.accessKey, this.secretKey)
                .build();
        // 上传文件到客户端
        try (InputStream inputStream = file.getInputStream()) {
            client.putObject(PutObjectArgs.builder()
                    .bucket(this.bucketVideo)        // 指定 Bucket
                    .contentType(contentType)    // 指定 Content Type
                    .object(filePath)            // 指定文件的路径
                    .stream(inputStream, size, -1) // 文件的 Inputstream 流
                    .build());
        }
        // 返回最终的访问路径
        return ResponseEntity.ok(this.baseUrl + this.bucketVideo + filePath);
    }

    @ApiOperation("压缩包文件的上传都放在这里，会返回一个存储的url，在浏览器上可以直接打开,没有删除，直接修改上传到元素中的url")
    @PostMapping(path = "/Zip", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<String> uploadZip(@RequestParam("file") MultipartFile file) throws Exception {
        // 文件大小
        long size = file.getSize();
        if (size == 0) {
            return ResponseEntity.badRequest().body("禁止上传空文件");
        }
        // 文件名称
        String fileName = file.getOriginalFilename();
        // 文件后缀
        String ext = "";
        int index = fileName.lastIndexOf(".");
        if (index == -1) {
            return ResponseEntity.badRequest().body("禁止上传无后缀的文件");
        }

        String name =fileName.substring(0,index);
        ext = fileName.substring(index);

        // 文件类型
        String contentType = file.getContentType();
        if (contentType == null) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }
        // 根据日期打散目录，使用 UUID 重命名文件
        // 根据日期打散目录，使用 UUID 重命名文件
        String filePath = formatter.format(LocalDate.now()) +name+
                UUID.randomUUID().toString().replace("-", "") + ext;

        log.info("文件名称：{}", fileName);
        log.info("文件大小：{}", size);
        log.info("文件类型：{}", contentType);
        log.info("文件路径：{}", filePath);
        // 实例化客户端
        MinioClient client = MinioClient.builder()
                .endpoint(this.endpoint)
                .credentials(this.accessKey, this.secretKey)
                .build();
        // 上传文件到客户端
        try (InputStream inputStream = file.getInputStream()) {
            client.putObject(PutObjectArgs.builder()
                    .bucket(this.bucketZip)        // 指定 Bucket
                    .contentType(contentType)    // 指定 Content Type
                    .object(filePath)            // 指定文件的路径
                    .stream(inputStream, size, -1) // 文件的 Inputstream 流
                    .build());
        }

        // 避免中文乱码，使用UTF-8 ISO-8859-1字符集重新编码
        filePath=new String(filePath.getBytes("UTF-8"),"ISO-8859-1");

        // 返回最终的访问路径
        return ResponseEntity.ok(this.baseUrl + this.bucketZip + filePath);
    }

    //    @GetMapping(value = "/preview")
//    public void getPreview3(@RequestParam(value = "name") String name, HttpServletResponse response, HttpServletRequest request) {
////        String path = "F:/"+name;
//        String path = "/usr/minio/data/" + name;
//        log.info(path);
////        test : http://localhost:8080/upload/preview?name=/embvideo/2024/05/12/68479bb4625a420d8dbb380667e171a2.mp4
//        try {
//            MultipartFileSender.fromFile(new File(path))
//                    .with(request)
//                    .with(response)
//                    .serveResource();
//        } catch (Exception e) {
////             TODO Auto-generated catch block
//            log.info(e.getMessage());
//            e.printStackTrace();
//        }
//    }
    @GetMapping(value = "/preview")
    public void getPreview3(@RequestParam(value = "name") String name, HttpServletResponse response, HttpServletRequest request) {
        String path = "/usr/minio/data/" + name;
        log.info("Serving file from path: " + path);

        File file = new File(path);
        if (!file.exists()) {
            log.error("File not found: " + path);
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);  // 返回404状态码
            return;
        }
        if (file.isDirectory()) {
            log.error("The specified path is a directory, not a file: " + path);
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);  // 返回400状态码
            return;
        }

        try {
            MultipartFileSender.fromFile(file)
                    .with(request)
                    .with(response)
                    .serveResource();
        } catch (Exception e) {
            log.error("Error serving file: " + e.getMessage(), e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);  // 返回500状态码
        }
    }


}
