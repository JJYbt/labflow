package com.labflow.upload;

import com.labflow.auth.Auth;
import com.labflow.config.AppPaths;
import com.labflow.database.Db;
import com.labflow.error.ApiException;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class Uploads {
    private final Path directory; private final Db db;
    public Uploads(Db db,@Value("${app.data-dir:}") String dir) throws Exception {this.db=db;directory=AppPaths.uploadsDir(dir);Files.createDirectories(directory);}
    public Map<String,Object> save(MultipartFile file,Auth.User user) throws Exception {
        user.requireStaff();
        if(file.isEmpty()||file.getSize()>5*1024*1024) throw new ApiException(400,"请选择 5 MB 以内的 PNG 或 JPEG 图片");
        BufferedImage source;
        try(var stream=ImageIO.createImageInputStream(file.getInputStream())) {
            var readers=ImageIO.getImageReaders(stream);if(!readers.hasNext()) throw new ApiException(400,"文件不是有效图片");
            var reader=readers.next();try { reader.setInput(stream);String format=reader.getFormatName();
                if(!format.equalsIgnoreCase("PNG")&&!format.equalsIgnoreCase("JPEG")) throw new ApiException(400,"只支持 PNG 和 JPEG 图片");
                if((long)reader.getWidth(0)*reader.getHeight(0)>20_000_000) throw new ApiException(400,"图片像素过大，请压缩后上传");source=reader.read(0);
            } finally {reader.dispose();}
        } catch (IOException e) {
            throw new ApiException(400,"图片已损坏或无法解码，请重新选择 PNG 或 JPEG 图片");
        }
        String id=UUID.randomUUID().toString();
        ImageIO.write(scale(source,1600),"jpg",directory.resolve(id+".jpg").toFile());
        ImageIO.write(scale(source,360),"jpg",directory.resolve(id+"-thumb.jpg").toFile());
        String url="/uploads/"+id+".jpg",thumb="/uploads/"+id+"-thumb.jpg";
        String name=Objects.toString(file.getOriginalFilename(),"image");if(name.length()>200) name=name.substring(name.length()-200);
        long key=db.insert("INSERT INTO attachment(user_id,url,thumbnail_url,original_name,created_at) VALUES(?,?,?,?,?)",user.id(),url,thumb,name,Db.now());
        return Map.of("id",key,"url",url,"thumbnailUrl",thumb);
    }
    private BufferedImage scale(BufferedImage source,int limit) {
        double ratio=Math.min(1,limit/(double)Math.max(source.getWidth(),source.getHeight()));
        var result=new BufferedImage(Math.max(1,(int)(source.getWidth()*ratio)),Math.max(1,(int)(source.getHeight()*ratio)),BufferedImage.TYPE_INT_RGB);
        var g=result.createGraphics();g.setColor(Color.WHITE);g.fillRect(0,0,result.getWidth(),result.getHeight());g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.drawImage(source,0,0,result.getWidth(),result.getHeight(),null);g.dispose();return result;
    }
}
