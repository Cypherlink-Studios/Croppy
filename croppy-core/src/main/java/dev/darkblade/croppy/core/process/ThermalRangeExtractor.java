package dev.darkblade.croppy.core.process;

import dev.darkblade.croppy.api.expression.Expression;
import dev.darkblade.croppy.api.process.PhaseDefinition;
import dev.darkblade.croppy.api.process.ProcessDefinition;
import dev.darkblade.croppy.api.process.ThermalRange;
import dev.darkblade.croppy.core.expression.ComparisonNode;
import dev.darkblade.croppy.core.expression.ExpressionNode;
import dev.darkblade.croppy.core.expression.LiteralNode;
import dev.darkblade.croppy.core.expression.LogicalNode;
import dev.darkblade.croppy.core.expression.TokenType;
import dev.darkblade.croppy.core.expression.UnaryNode;
import dev.darkblade.croppy.core.expression.VariableNode;

import java.util.Optional;

/**
 * Pure-core AST inspector extracting structured {@link ThermalRange} operating constraints
 * from compiled process start conditions and phase condition expressions.
 */
public final class ThermalRangeExtractor {

    private ThermalRangeExtractor() {
    }

    /**
     * Extracts operating temperature bounds from a single compiled {@link Expression}.
     *
     * @param expression compiled condition expression
     * @return extracted thermal range, or empty if no unambiguous temperature constraints exist
     */
    public static Optional<ThermalRange> extract(Expression expression) {
        if (!(expression instanceof ExpressionNode node)) {
            return Optional.empty();
        }
        return extractNode(node);
    }

    /**
     * Extracts the combined operating temperature bounds across a {@link ProcessDefinition}'s
     * start conditions and all phase conditions.
     *
     * @param process process definition to inspect
     * @return merged thermal range, or empty if no thermal constraints exist
     */
    public static Optional<ThermalRange> extractProcessRange(ProcessDefinition process) {
        if (process == null) {
            return Optional.empty();
        }
        ThermalRange combined = extract(process.startConditions()).orElse(null);
        for (PhaseDefinition phase : process.phases()) {
            Optional<ThermalRange> phaseRange = extract(phase.condition());
            if (phaseRange.isPresent()) {
                combined = (combined == null) ? phaseRange.get() : combined.merge(phaseRange.get());
            }
        }
        return Optional.ofNullable(combined);
    }

    private static Optional<ThermalRange> extractNode(ExpressionNode node) {
        if (node instanceof LogicalNode logical) {
            if (logical.operator() == TokenType.AND) {
                Optional<ThermalRange> left = extractNode(logical.left());
                Optional<ThermalRange> right = extractNode(logical.right());
                if (left.isPresent() && right.isPresent()) {
                    return Optional.of(left.get().merge(right.get()));
                }
                return left.isPresent() ? left : right;
            }
            // Disjunctive (OR) conditions cannot safely be collapsed into a single interval
            return Optional.empty();
        }

        if (node instanceof ComparisonNode cmp) {
            return extractComparison(cmp);
        }

        return Optional.empty();
    }

    private static Optional<ThermalRange> extractComparison(ComparisonNode cmp) {
        ExpressionNode left = cmp.left();
        ExpressionNode right = cmp.right();
        TokenType op = cmp.operator();

        if (left instanceof VariableNode var && isTemperatureVariable(var.variableName())) {
            Double value = extractNumericLiteral(right);
            if (value != null) {
                return fromOperator(op, value);
            }
        } else if (right instanceof VariableNode var && isTemperatureVariable(var.variableName())) {
            Double value = extractNumericLiteral(left);
            if (value != null) {
                return fromOperator(invertOperator(op), value);
            }
        }
        return Optional.empty();
    }

    private static Optional<ThermalRange> fromOperator(TokenType op, double value) {
        if (op == null || Double.isNaN(value) || Double.isInfinite(value)) {
            return Optional.empty();
        }
        return switch (op) {
            case GREATER_THAN_OR_EQUAL -> Optional.of(ThermalRange.atLeast(value));
            case GREATER_THAN -> Optional.of(ThermalRange.above(value));
            case LESS_THAN_OR_EQUAL -> Optional.of(ThermalRange.atMost(value));
            case LESS_THAN -> Optional.of(ThermalRange.below(value));
            case EQUAL -> Optional.of(ThermalRange.exact(value));
            default -> Optional.empty();
        };
    }

    private static TokenType invertOperator(TokenType op) {
        return switch (op) {
            case GREATER_THAN_OR_EQUAL -> TokenType.LESS_THAN_OR_EQUAL;
            case GREATER_THAN -> TokenType.LESS_THAN;
            case LESS_THAN_OR_EQUAL -> TokenType.GREATER_THAN_OR_EQUAL;
            case LESS_THAN -> TokenType.GREATER_THAN;
            case EQUAL -> TokenType.EQUAL;
            default -> null;
        };
    }

    private static boolean isTemperatureVariable(String variableName) {
        if (variableName == null) {
            return false;
        }
        return "station.temperature".equalsIgnoreCase(variableName)
                || "thermal.temp".equalsIgnoreCase(variableName);
    }

    private static Double extractNumericLiteral(ExpressionNode node) {
        if (node instanceof LiteralNode lit) {
            Object val = lit.value();
            if (val instanceof Number num) {
                return num.doubleValue();
            }
            if (val instanceof String str) {
                try {
                    return Double.parseDouble(str.trim());
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        } else if (node instanceof UnaryNode unary && unary.operator() == TokenType.MINUS) {
            Double inner = extractNumericLiteral(unary.target());
            return (inner != null) ? -inner : null;
        }
        return null;
    }
}
