package dev.agentworkshq.os.projects.service;

import dev.agentworkshq.os.core.service.ActivityLogger;
import dev.agentworkshq.os.core.service.CurrentUserContext;
import dev.agentworkshq.os.projects.dto.ProductRequest;
import dev.agentworkshq.os.projects.dto.ProductResponse;
import dev.agentworkshq.os.projects.entity.Product;
import dev.agentworkshq.os.projects.repository.GoalRepository;
import dev.agentworkshq.os.projects.repository.ProductRepository;
import dev.agentworkshq.os.projects.repository.TaskCommentRepository;
import dev.agentworkshq.os.projects.repository.TaskRepository;
import dev.agentworkshq.os.projects.repository.TeamRepository;
import java.time.Instant;
import dev.agentworkshq.os.shared.constants.ErrorMessages;
import dev.agentworkshq.os.shared.exception.ServiceException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final TeamRepository teamRepository;
    private final TaskRepository taskRepository;
    private final TaskCommentRepository commentRepository;
    private final GoalRepository goalRepository;
    private final ProjectLookup lookup;
    private final ProjectAccess access;
    private final CurrentUserContext currentUser;
    private final ActivityLogger activityLogger;

    ProductService(ProductRepository productRepository, TeamRepository teamRepository, TaskRepository taskRepository,
                   TaskCommentRepository commentRepository, GoalRepository goalRepository, ProjectLookup lookup,
                   ProjectAccess access, CurrentUserContext currentUser, ActivityLogger activityLogger) {
        this.productRepository = productRepository;
        this.teamRepository = teamRepository;
        this.taskRepository = taskRepository;
        this.commentRepository = commentRepository;
        this.goalRepository = goalRepository;
        this.lookup = lookup;
        this.access = access;
        this.currentUser = currentUser;
        this.activityLogger = activityLogger;
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> list(Pageable pageable) {
        return productRepository.findByOrgId(currentUser.orgId(), pageable).map(ProjectMapper::toResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse get(Long id) {
        return ProjectMapper.toResponse(lookup.product(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        access.requireAdmin();
        Product product = new Product();
        product.setOrgId(currentUser.orgId());
        apply(request, product);
        productRepository.save(product);
        log(ProjectActivityAction.PRODUCT_CREATED, product);
        return ProjectMapper.toResponse(product);
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = lookup.productForUpdate(id);
        access.requireAdmin();
        apply(request, product);
        // Written now, so that the response carries the new update time.
        productRepository.flush();
        log(ProjectActivityAction.PRODUCT_UPDATED, product);
        return ProjectMapper.toResponse(product);
    }

    /** Marks the product, its goals and its tasks as deleted. Refused while it still has teams. */
    @Transactional
    public void delete(Long id) {
        Product product = lookup.productForUpdate(id);
        access.requireAdmin();
        if (teamRepository.existsByProductIdAndProductOrgId(product.getId(), currentUser.orgId())) {
            throw new ServiceException(ErrorMessages.E016);
        }
        Instant now = Instant.now();
        // The goals, then the tasks in the order of their ids: see ProjectLookup.
        goalRepository.softDeleteByProductId(product.getId(), now);
        taskRepository.lockIdsByProductId(product.getId());
        // The comments before the tasks: they are found through their tasks, which are hidden once deleted.
        commentRepository.softDeleteByProductId(product.getId(), now);
        taskRepository.softDeleteByProductId(product.getId(), now);
        product.setDeleted(true);
        log(ProjectActivityAction.PRODUCT_DELETED, product);
    }

    private static void apply(ProductRequest request, Product product) {
        product.setName(request.name().strip());
        product.setDescription(ProjectMapper.optionalText(request.description()));
    }

    private void log(ProjectActivityAction action, Product product) {
        activityLogger.log(action, "product " + product.getId());
    }
}
