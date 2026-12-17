package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UploadSignatureResponse;
import DoAn2026.Common.Dto.UserSummaryResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Exception.CommonErrorCode;
import DoAn2026.Common.Media.CloudinaryClient;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TextUtils;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.CloudinaryProperties;
import DoAn2026.SocialService.Dto.Request.ArticleFeaturedRequest;
import DoAn2026.SocialService.Dto.Request.ArticleRequest;
import DoAn2026.SocialService.Dto.Response.AdminArticleResponse;
import DoAn2026.SocialService.Dto.Response.ArticleDetailResponse;
import DoAn2026.SocialService.Dto.Response.ArticleSummaryResponse;
import DoAn2026.SocialService.Entity.Article;
import DoAn2026.SocialService.Enums.ArticleStatus;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Mapper.ArticleMapper;
import DoAn2026.SocialService.Repository.ArticleRepository;
import DoAn2026.SocialService.Repository.ArticleSpecifications;
import DoAn2026.SocialService.Service.ArticleService;
import DoAn2026.SocialService.Service.UserCopyService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Bài báo: người dùng đọc bài đã đăng; admin soạn, đăng, gỡ, sắp bài nổi bật.
 * Gộp ArticleServiceImpl (người dùng) và AdminArticleServiceImpl.
 */
@Service
public class ArticleServiceImpl implements ArticleService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.asc("id"));

    private static final Sort RECENTLY_UPDATED = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.asc("id"));
    private static final DateTimeFormatter MONTH_FOLDER = DateTimeFormatter.ofPattern("yyyy-MM").withZone(ApiConstants.VIETNAM_ZONE);

    private final ArticleRepository articleRepository;
    private final UserCopyService userCopyService;
    private final CloudinaryClient cloudinaryClient;
    private final CloudinaryProperties cloudinaryProperties;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public ArticleServiceImpl(ArticleRepository articleRepository,
                                   UserCopyService userCopyService,
                                   CloudinaryClient cloudinaryClient,
                                   CloudinaryProperties cloudinaryProperties,
                                   Clock clock,
                                   PlatformTransactionManager transactionManager) {
        this.articleRepository = articleRepository;
        this.userCopyService = userCopyService;
        this.cloudinaryClient = cloudinaryClient;
        this.cloudinaryProperties = cloudinaryProperties;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    // ---------- Người dùng: chỉ bài đã đăng ----------

    @Override
    @Transactional(readOnly = true)
    public List<ArticleSummaryResponse> getFeatured(int limit) {
        return articleRepository.findFeatured(PageRequest.of(0, limit)).stream().map(ArticleMapper::toSummary).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ArticleSummaryResponse> getArticles(String keyword, int page, int size) {
        Specification<Article> spec = Specification.where(ArticleSpecifications.status(ArticleStatus.PUBLISHED))
                .and(ArticleSpecifications.keyword(keyword));
        return PageResponse.from(articleRepository.findAll(spec, PageRequest.of(page, size, NEWEST_FIRST))
                .map(ArticleMapper::toSummary));
    }

    // Bài nháp trả NOT_FOUND như bài không tồn tại: người dùng không biết có bài sắp đăng
    @Override
    @Transactional(readOnly = true)
    public ArticleDetailResponse getArticle(Long id) {
        return articleRepository.findById(id)
                .filter(a -> a.getStatus() == ArticleStatus.PUBLISHED)
                .map(ArticleMapper::toDetail)
                .orElseThrow(() -> new AppException(SocialErrorCode.ARTICLE_NOT_FOUND));
    }

    // ---------- Admin: soạn, đăng, gỡ, sắp bài nổi bật ----------

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdminArticleResponse> searchForAdmin(ArticleStatus status, Boolean featured, String keyword,
                                                          int page, int size) {
        Specification<Article> spec = Specification.where(ArticleSpecifications.status(status))
                .and(ArticleSpecifications.featured(featured))
                .and(ArticleSpecifications.keyword(keyword));
        Page<Article> articles = articleRepository.findAll(spec, PageRequest.of(page, size, RECENTLY_UPDATED));
        // Tên tác giả của cả trang: một truy vấn IN
        List<String> authorIds = articles.getContent().stream().map(Article::getAuthorId).distinct().toList();
        Map<String, UserSummaryResponse> authors = authorIds.isEmpty() ? Map.of() : userCopyService.summaries(authorIds);
        return PageResponse.from(articles.map(a -> ArticleMapper.toAdmin(a, nameOf(authors.get(a.getAuthorId())))));
    }

    @Override
    @Transactional(readOnly = true)
    public AdminArticleResponse getForAdmin(Long id) {
        return toResponse(load(id));
    }

    @Override
    public AdminArticleResponse create(ArticleRequest request) {
        String me = SecurityUtils.getCurrentUserId();
        validateCover(request);
        Article article = Article.builder()
                .status(ArticleStatus.DRAFT)
                .featured(false)
                .authorId(me)
                .build();
        apply(article, request);
        return toResponse(Objects.requireNonNull(transaction.execute(status -> articleRepository.save(article))));
    }

    @Override
    public AdminArticleResponse update(Long id, ArticleRequest request) {
        validateCover(request);
        return write(id, article -> {
            String oldCover = article.getCoverPublicId();
            apply(article, request);
            // Ảnh bìa đổi hoặc bị bỏ: ảnh cũ không còn bài nào dùng
            if (oldCover != null && !oldCover.equals(article.getCoverPublicId())) {
                cloudinaryClient.deleteImageAfterCommit(oldCover);
            }
        });
    }

    @Override
    public AdminArticleResponse publish(Long id) {
        return write(id, article -> {
            if (article.getStatus() == ArticleStatus.PUBLISHED) {
                throw new AppException(SocialErrorCode.ARTICLE_ALREADY_IN_STATUS);
            }
            article.setStatus(ArticleStatus.PUBLISHED);
            article.setPublishedAt(TimeUtils.now(clock));
        });
    }

    // Bỏ nổi bật cùng lúc: ràng buộc ck_articles_featured không cho bài nháp nổi bật
    @Override
    public AdminArticleResponse unpublish(Long id) {
        return write(id, article -> {
            if (article.getStatus() == ArticleStatus.DRAFT) {
                throw new AppException(SocialErrorCode.ARTICLE_ALREADY_IN_STATUS);
            }
            article.setStatus(ArticleStatus.DRAFT);
            article.setPublishedAt(null);
            article.setFeatured(false);
            article.setFeaturedOrder(null);
        });
    }

    @Override
    public AdminArticleResponse setFeatured(Long id, ArticleFeaturedRequest request) {
        return write(id, article -> {
            if (Boolean.TRUE.equals(request.getFeatured())) {
                if (article.getStatus() != ArticleStatus.PUBLISHED) {
                    throw new AppException(SocialErrorCode.ARTICLE_NOT_PUBLISHED);
                }
                article.setFeatured(true);
                article.setFeaturedOrder(request.getFeaturedOrder().shortValue());
            } else {
                article.setFeatured(false);
                article.setFeaturedOrder(null);
            }
        });
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Article article = load(id);
        articleRepository.delete(article);
        cloudinaryClient.deleteImageAfterCommit(article.getCoverPublicId());
    }

    // Mỗi tháng một thư mục để dễ dọn ảnh mồ côi trên Cloudinary
    @Override
    public UploadSignatureResponse createCoverSignature() {
        return cloudinaryClient.sign(cloudinaryProperties.getArticleFolderPrefix() + "/" + MONTH_FOLDER.format(TimeUtils.now(clock)));
    }

    /**
     * Mọi thao tác sửa đi qua đây: hai admin sửa cùng một bài thì @Version chặn người lưu sau
     * (lỗi xảy ra lúc commit nên phải bắt ngoài transaction) và trả CONFLICT thay vì 500.
     */
    private AdminArticleResponse write(Long id, Consumer<Article> change) {
        try {
            Article article = transaction.execute(status -> {
                Article loaded = load(id);
                change.accept(loaded);
                return loaded;
            });
            // Dựng response sau commit: updated_at mới được gán lúc flush
            return toResponse(Objects.requireNonNull(article));
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new AppException(CommonErrorCode.CONFLICT);
        }
    }

    private void apply(Article article, ArticleRequest request) {
        article.setTitle(request.getTitle().trim());
        article.setSummary(request.getSummary().trim());
        // Markdown lưu nguyên văn (kể cả khoảng trắng đầu dòng có nghĩa trong Markdown)
        article.setContent(request.getContent());
        article.setCoverPublicId(TextUtils.trimToNull(request.getCoverPublicId()));
        article.setCoverUrl(TextUtils.trimToNull(request.getCoverUrl()));
        article.setSourceUrl(TextUtils.trimToNull(request.getSourceUrl()));
    }

    // Cặp coverPublicId/coverUrl đã được @MediaPair kiểm tra; ở đây kiểm tra đúng cloud và đúng thư mục bài báo
    private void validateCover(ArticleRequest request) {
        if (TextUtils.trimToNull(request.getCoverPublicId()) != null) {
            cloudinaryClient.validateImage(request.getCoverUrl(), request.getCoverPublicId(),
                    cloudinaryProperties.getArticleFolderPrefix());
        }
    }

    private Article load(Long id) {
        return articleRepository.findById(id).orElseThrow(() -> new AppException(SocialErrorCode.ARTICLE_NOT_FOUND));
    }

    private AdminArticleResponse toResponse(Article article) {
        UserSummaryResponse author = userCopyService.summaries(List.of(article.getAuthorId())).get(article.getAuthorId());
        return ArticleMapper.toAdmin(article, nameOf(author));
    }

    private static String nameOf(UserSummaryResponse user) {
        return user == null ? null : user.getDisplayName();
    }
}
