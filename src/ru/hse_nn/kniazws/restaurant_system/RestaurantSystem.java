package ru.hse_nn.kniazws.restaurant_system;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.*;

/**
 * Класс, представляющий заказ в ресторане.
 * Содержит всю информацию о заказе, включая временные метки.
 */
class Order implements Comparable<Order> {
    /** Уникальный идентификатор заказа */
    private final int id;

    /** Название блюда */
    private final String dish;

    /** Идентификатор официанта, принявшего заказ */
    private final int waiterId;

    /** Время создания заказа в миллисекундах */
    private final long creationTime;

    /** Время начала приготовления заказа */
    private long startCookingTime;

    /** Время окончания приготовления заказа */
    private long finishCookingTime;

    /** Приоритет заказа (для упорядочивания) */
    private final int priority;

    /**
     * Создает новый заказ.
     *
     * @param id уникальный идентификатор заказа
     * @param dish название блюда
     * @param waiterId идентификатор официанта
     * @param priority приоритет заказа (меньше = выше приоритет)
     */
    public Order(int id, String dish, int waiterId, int priority) {
        this.id = id;
        this.dish = dish;
        this.waiterId = waiterId;
        this.creationTime = System.currentTimeMillis();
        this.priority = priority;
    }

    /**
     * Возвращает уникальный идентификатор заказа.
     *
     * @return идентификатор заказа
     */
    public int getId() { return id; }

    /**
     * Возвращает название блюда.
     *
     * @return название блюда
     */
    public String getDish() { return dish; }

    /**
     * Возвращает идентификатор официанта.
     *
     * @return идентификатор официанта
     */
    public int getWaiterId() { return waiterId; }

    /**
     * Возвращает время создания заказа.
     *
     * @return время создания в миллисекундах
     */
    public long getCreationTime() { return creationTime; }

    /**
     * Возвращает время начала приготовления.
     *
     * @return время начала приготовления в миллисекундах
     */
    public long getStartCookingTime() { return startCookingTime; }

    /**
     * Устанавливает время начала приготовления.
     *
     * @param time время начала приготовления в миллисекундах
     */
    public void setStartCookingTime(long time) { this.startCookingTime = time; }

    /**
     * Возвращает время окончания приготовления.
     *
     * @return время окончания приготовления в миллисекундах
     */
    public long getFinishCookingTime() { return finishCookingTime; }

    /**
     * Устанавливает время окончания приготовления.
     *
     * @param time время окончания приготовления в миллисекундах
     */
    public void setFinishCookingTime(long time) { this.finishCookingTime = time; }

    /**
     * Возвращает приоритет заказа.
     *
     * @return приоритет заказа
     */
    public int getPriority() { return priority; }

    /**
     * Возвращает строковое представление заказа.
     *
     * @return строка с информацией о заказе
     */
    @Override
    public String toString() {
        return String.format("Заказ #%d: %s (официант %d)", id, dish, waiterId);
    }

    /**
     * Сравнивает заказы по приоритету и времени создания.
     *
     * @param other другой заказ для сравнения
     * @return результат сравнения
     */
    @Override
    public int compareTo(Order other) {
        int priorityCompare = Integer.compare(this.priority, other.priority);
        if (priorityCompare != 0) {
            return priorityCompare;
        }
        return Long.compare(this.creationTime, other.creationTime);
    }
}

/**
 * Класс, представляющий официанта в ресторане.
 * Официант работает в отдельном потоке и выполняет следующие задачи:
 * 1. Принимает заказы от клиентов
 * 2. Передает заказы на кухню
 * 3. Дожидается готовности блюда
 * 4. Доставляет готовые блюда клиентам
 *
 * Реализует интерфейс Runnable для работы в отдельном потоке.
 */
class Waiter implements Runnable {
    /** Уникальный идентификатор официанта */
    private final int id;

    /** Очередь заказов на кухню */
    private final BlockingQueue<Order> kitchenQueue;

    /** Очередь готовых заказов для данного официанта */
    private final BlockingQueue<Order> completedOrders;

    /** Счетчик заказов для генерации уникальных ID */
    private final AtomicInteger orderCounter;

    /** Флаг работы официанта */
    private volatile boolean isRunning = true;

    /** Генератор случайных чисел для имитации задержек */
    private final Random random = new Random();

    /** Очередь клиентов для данного официанта */
    private final BlockingQueue<String> clientQueue;

    /**
     * Создает нового официанта.
     *
     * @param id уникальный идентификатор официанта
     * @param kitchenQueue общая очередь заказов на кухню
     * @param orderCounter общий счетчик заказов
     */
    public Waiter(int id, BlockingQueue<Order> kitchenQueue, AtomicInteger orderCounter) {
        this.id = id;
        this.kitchenQueue = kitchenQueue;
        this.orderCounter = orderCounter;
        this.completedOrders = new LinkedBlockingQueue<>();
        this.clientQueue = new LinkedBlockingQueue<>(10);
    }

    /**
     * Добавляет клиента в очередь официанта.
     *
     * @param clientName имя клиента
     * @return true если клиент добавлен, false если очередь переполнена
     */
    public boolean addClient(String clientName) {
        return clientQueue.offer(clientName);
    }

    /**
     * Метод для получения готового заказа от кухни.
     * Вызывается кухней при готовности заказа.
     *
     * @param order готовый заказ
     */
    public void receiveCompletedOrder(Order order) {
        try {
            completedOrders.put(order);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Основной рабочий цикл официанта.
     * Бесконечно выполняет прием и обработку заказов до тех пор,
     * пока не будет установлен флаг остановки.
     */
    @Override
    public void run() {
        System.out.printf("[ОФИЦИАНТ %d] Начинаю работу%n", id);

        while (isRunning && !Thread.currentThread().isInterrupted()) {
            try {
                // 1. Принять заказ от клиента
                String clientName = clientQueue.poll(100, TimeUnit.MILLISECONDS);
                if (clientName == null) {
                    continue; // Нет клиентов, продолжаем ждать
                }

                System.out.printf("[ОФИЦИАНТ %d] Обслуживаю клиента: %s%n", id, clientName);

                // Имитация времени приема заказа
                Thread.sleep(random.nextInt(1000) + 500);

                // Создание нового заказа
                int orderId = orderCounter.incrementAndGet();
                String[] dishes = {"Пицца", "Паста", "Стейк", "Салат", "Суши", "Бургер"};
                String dish = dishes[random.nextInt(dishes.length)];

                Order order = new Order(orderId, dish, id, orderId); // Приоритет = порядковый номер
                System.out.printf("[ОФИЦИАНТ %d] Принял заказ: %s от %s%n", id, order, clientName);

                // 2. Поместить заказ в очередь кухни
                boolean orderPlaced = false;
                while (!orderPlaced && isRunning && !Thread.currentThread().isInterrupted()) {
                    try {
                        if (kitchenQueue.offer(order, 100, TimeUnit.MILLISECONDS)) {
                            orderPlaced = true;
                            System.out.printf("[ОФИЦИАНТ %d] Передал %s на кухню (в очереди: %d)%n",
                                    id, order, kitchenQueue.size());
                        } else {
                            // 3. Ситуация, когда официант ждёт освободившегося повара
                            System.out.printf("[ОФИЦИАНТ %d] Кухня перегружена, жду... (в очереди: %d)%n",
                                    id, kitchenQueue.size());
                            Thread.sleep(500);
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }

                if (!orderPlaced) {
                    continue;
                }

                // 3. Дождаться сигнала о готовности блюда
                System.out.printf("[ОФИЦИАНТ %d] Жду готовности заказа #%d%n", id, orderId);
                Order completedOrder = completedOrders.poll(30, TimeUnit.SECONDS);

                if (completedOrder == null) {
                    System.out.printf("[ОФИЦИАНТ %d] Таймаут ожидания заказа #%d%n", id, orderId);
                    continue;
                }

                // 4. Отнести блюдо клиенту
                long deliveryTime = System.currentTimeMillis();
                long totalTime = deliveryTime - completedOrder.getCreationTime();
                long cookingTime = completedOrder.getFinishCookingTime() - completedOrder.getStartCookingTime();
                long waitingTime = completedOrder.getStartCookingTime() - completedOrder.getCreationTime();

                System.out.printf("[ОФИЦИАНТ %d] Доставляю %s клиенту %s | Общее время: %dмс (ожидание: %dмс, готовка: %dмс)%n",
                        id, completedOrder, clientName, totalTime, waitingTime, cookingTime);

                // Имитация времени доставки
                Thread.sleep(random.nextInt(500) + 200);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.printf("[ОФИЦИАНТ %d] Получен сигнал прерывания%n", id);
                break;
            }
        }

        System.out.printf("[ОФИЦИАНТ %d] Завершаю работу%n", id);

        // Очистка очередей при завершении
        if (!completedOrders.isEmpty()) {
            System.out.printf("[ОФИЦИАНТ %d] Отменяю %d невыполненных заказов%n", id, completedOrders.size());
        }
    }

    /**
     * Останавливает работу официанта.
     */
    public void stop() {
        isRunning = false;
    }

    /**
     * Возвращает количество ожидающих клиентов.
     *
     * @return количество клиентов в очереди
     */
    public int getWaitingClientsCount() {
        return clientQueue.size();
    }
}

/**
 * Класс, представляющий кухню ресторана.
 * Управляет пулом поваров и обработкой заказов из очереди.
 */
class Kitchen {
    /** Пул потоков для поваров */
    private final ExecutorService chefsPool;

    /** Очередь заказов */
    private final BlockingQueue<Order> orderQueue;

    /** Карта зарегистрированных официантов */
    private final Map<Integer, Waiter> waiters;

    /** Флаг работы кухни */
    private volatile boolean isRunning = true;

    /** Генератор случайных чисел для времени приготовления */
    private final Random random = new Random();

    /** Счетчик приготовленных заказов */
    private final AtomicInteger completedOrdersCount = new AtomicInteger(0);

    /**
     * Создает новую кухню с указанным количеством поваров.
     *
     * @param chefsCount количество поваров в пуле
     * @param orderQueue очередь заказов
     * @param waiters карта официантов для доставки готовых заказов
     */
    public Kitchen(int chefsCount, BlockingQueue<Order> orderQueue, Map<Integer, Waiter> waiters) {
        this.orderQueue = orderQueue;
        this.waiters = waiters;
        this.chefsPool = Executors.newFixedThreadPool(chefsCount, new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(1);

            @Override
            public Thread newThread(Runnable r) {
                Thread thread = new Thread(r, "Повар-" + counter.getAndIncrement());
                thread.setDaemon(true);
                return thread;
            }
        });

        // Запуск всех поваров
        for (int i = 0; i < chefsCount; i++) {
            chefsPool.submit(this::chefRoutine);
        }
    }

    /**
     * Рабочая рутина повара.
     * Каждый повар выполняет бесконечный цикл:
     * 1. Берет заказ из очереди
     * 2. Готовит его (имитация задержкой)
     * 3. Передает готовый заказ официанту
     */
    private void chefRoutine() {
        String chefName = Thread.currentThread().getName();
        System.out.printf("[%s] Начинаю работу%n", chefName);

        while (isRunning && !Thread.currentThread().isInterrupted()) {
            try {
                // Получение заказа из очереди
                Order order = orderQueue.poll(100, TimeUnit.MILLISECONDS);

                if (order != null) {
                    order.setStartCookingTime(System.currentTimeMillis());
                    System.out.printf("[%s] Начинаю готовить %s | В очереди: %d%n",
                            chefName, order, orderQueue.size());

                    // Имитация времени приготовления (зависит от типа блюда)
                    int cookingTime = getCookingTime(order.getDish());

                    // Разбиваем приготовление на части для возможности прерывания
                    long startTime = System.currentTimeMillis();
                    long elapsed = 0;

                    while (elapsed < cookingTime && isRunning && !Thread.currentThread().isInterrupted()) {
                        Thread.sleep(Math.min(100, cookingTime - elapsed));
                        elapsed = System.currentTimeMillis() - startTime;
                    }

                    if (!isRunning || Thread.currentThread().isInterrupted()) {
                        System.out.printf("[%s] Прерываю приготовление %s%n", chefName, order);
                        // Возвращаем заказ в очередь
                        orderQueue.put(order);
                        break;
                    }

                    order.setFinishCookingTime(System.currentTimeMillis());
                    System.out.printf("[%s] Приготовил %s за %dмс%n",
                            chefName, order, cookingTime);

                    // Передача готового блюда обратно официанту
                    Waiter waiter = waiters.get(order.getWaiterId());
                    if (waiter != null) {
                        waiter.receiveCompletedOrder(order);
                        completedOrdersCount.incrementAndGet();
                    }
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.printf("[%s] Получен сигнал прерывания%n", chefName);
                break;
            }
        }

        System.out.printf("[%s] Завершаю работу%n", chefName);
    }

    /**
     * Возвращает время приготовления для указанного блюда.
     * Время зависит от сложности приготовления блюда.
     *
     * @param dish название блюда
     * @return время приготовления в миллисекундах
     */
    private int getCookingTime(String dish) {
        switch (dish) {
            case "Пицца": return random.nextInt(3000) + 2000; // 2-5 секунд
            case "Паста": return random.nextInt(2000) + 1500; // 1.5-3.5 секунд
            case "Стейк": return random.nextInt(4000) + 3000; // 3-7 секунд
            case "Салат": return random.nextInt(1000) + 500;  // 0.5-1.5 секунд
            case "Суши": return random.nextInt(2500) + 2000;  // 2-4.5 секунд
            case "Бургер": return random.nextInt(1500) + 1000; // 1-2.5 секунд
            default: return 2000;
        }
    }

    /**
     * Корректно останавливает работу кухни.
     * Завершает работу всех поваров и освобождает ресурсы.
     */
    public void shutdown() {
        System.out.println("[КУХНЯ] Начинаю завершение работы...");
        isRunning = false;

        chefsPool.shutdown();
        try {
            if (!chefsPool.awaitTermination(5, TimeUnit.SECONDS)) {
                System.out.println("[КУХНЯ] Принудительное завершение работы поваров...");
                chefsPool.shutdownNow();
            }
        } catch (InterruptedException e) {
            chefsPool.shutdownNow();
            Thread.currentThread().interrupt();
        }

        System.out.printf("[КУХНЯ] Осталось заказов в очереди: %d%n", orderQueue.size());
        System.out.printf("[КУХНЯ] Всего приготовлено заказов: %d%n", completedOrdersCount.get());
        System.out.println("[КУХНЯ] Работа завершена");
    }
}

/**
 * Класс для генерации клиентов.
 * Имитирует приход клиентов в ресторан.
 * Клиенты обращаются к случайным официантам.
 */
class ClientGenerator implements Runnable {
    /** Список официантов */
    private final List<Waiter> waiters;

    /** Флаг работы генератора */
    private volatile boolean isRunning = true;

    /** Генератор случайных чисел */
    private final Random random = new Random();

    /** Счетчик клиентов */
    private final AtomicInteger clientCounter = new AtomicInteger(1);

    /** Имена для клиентов */
    private static final String[] CLIENT_NAMES = {
            "Иван", "Мария", "Алексей", "Екатерина", "Дмитрий",
            "Ольга", "Сергей", "Анна", "Андрей", "Наталья"
    };

    /**
     * Создает генератор клиентов.
     *
     * @param waiters список официантов
     */
    public ClientGenerator(List<Waiter> waiters) {
        this.waiters = waiters;
    }

    /**
     * Основной рабочий цикл генератора клиентов.
     * Бесконечно создает клиентов через случайные промежутки времени.
     */
    @Override
    public void run() {
        System.out.println("[КЛИЕНТЫ] Начинают приходить");

        while (isRunning && !Thread.currentThread().isInterrupted()) {
            try {
                // Имитация случайного прихода клиентов
                Thread.sleep(random.nextInt(2000) + 1000);

                // Выбор случайного официанта
                if (waiters.isEmpty()) {
                    continue;
                }

                Waiter waiter = waiters.get(random.nextInt(waiters.size()));
                String clientName = CLIENT_NAMES[random.nextInt(CLIENT_NAMES.length)]
                        + " " + clientCounter.getAndIncrement();

                // Клиент пытается попасть к официанту
                if (waiter.addClient(clientName)) {
                    System.out.printf("[КЛИЕНТ] %s подошел к официанту %d (в очереди у официанта: %d)%n",
                            clientName, waiter.hashCode() % 100, waiter.getWaitingClientsCount());
                } else {
                    System.out.printf("[КЛИЕНТ] %s ушел, так как у официанта %d слишком большая очередь%n",
                            clientName, waiter.hashCode() % 100);
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("[КЛИЕНТЫ] Получен сигнал прерывания");
                break;
            }
        }

        System.out.println("[КЛИЕНТЫ] Перестали приходить");
    }

    /**
     * Останавливает генератор клиентов.
     */
    public void stop() {
        isRunning = false;
    }
}

/**
 * Главный класс ресторана.
 * Управляет запуском всей системы и взаимодействием компонентов.
 */
public class RestaurantSystem {
    /**
     * Главный метод для запуска системы ресторана.
     * Позволяет пользователю ввести параметры конфигурации.
     *
     * @param args аргументы командной строки (не используются)
     */
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);

        System.out.println("РЕСТОРАН 'МНОГОПОТОЧНЫЙ' - НАСТРОЙКА СИСТЕМЫ");

        // Ввод параметров от пользователя
        System.out.print("Введите количество официантов (1-10): ");
        int waiterCount = Math.max(1, Math.min(10, scanner.nextInt()));

        System.out.print("Введите количество поваров (1-5): ");
        int chefsCount = Math.max(1, Math.min(5, scanner.nextInt()));

        System.out.print("Введите размер очереди заказов (5-50): ");
        int queueSize = Math.max(5, Math.min(50, scanner.nextInt()));

        System.out.print("Введите время работы ресторана в секундах (10-120): ");
        int workTime = Math.max(10, Math.min(120, scanner.nextInt())) * 1000;

        System.out.println("\nЗАПУСК РЕСТОРАНА");

        // Общая очередь заказов (приоритетная, чтобы соблюдать порядок поступления)
        BlockingQueue<Order> kitchenQueue = new PriorityBlockingQueue<>(queueSize);

        // Счетчик заказов
        AtomicInteger orderCounter = new AtomicInteger(0);

        // Создание официантов
        List<Waiter> waiters = new ArrayList<>();
        Map<Integer, Waiter> waiterMap = new ConcurrentHashMap<>();
        List<Thread> waiterThreads = new ArrayList<>();

        for (int i = 1; i <= waiterCount; i++) {
            Waiter waiter = new Waiter(i, kitchenQueue, orderCounter);
            waiters.add(waiter);
            waiterMap.put(i, waiter);
            Thread waiterThread = new Thread(waiter, "Официант-" + i);
            waiterThread.setDaemon(true);
            waiterThreads.add(waiterThread);
            waiterThread.start();
        }

        // Создание кухни
        Kitchen kitchen = new Kitchen(chefsCount, kitchenQueue, waiterMap);

        // Запуск генератора клиентов
        ClientGenerator clientGenerator = new ClientGenerator(waiters);
        Thread clientThread = new Thread(clientGenerator, "Генератор-клиентов");
        clientThread.setDaemon(true);
        clientThread.start();

        // Работа ресторана в течение указанного времени
        try {
            System.out.println("\nРесторан работает...");
            Thread.sleep(workTime);
        } catch (InterruptedException e) {
            System.out.println("Работа ресторана прервана");
        }

        // Завершение работы
        System.out.println("\nРЕСТОРАН ЗАКРЫВАЕТСЯ");

        // Останавливаем генератор клиентов
        clientGenerator.stop();
        clientThread.interrupt();
        try {
            clientThread.join(2000);
        } catch (InterruptedException e) {
            System.out.println("Ошибка при завершении генератора клиентов");
        }

        // Останавливаем официанты
        for (Waiter waiter : waiters) {
            waiter.stop();
        }

        // Прерываем потоки официантов
        for (Thread waiterThread : waiterThreads) {
            waiterThread.interrupt();
        }

        // Ждем завершения официантов
        for (Thread waiterThread : waiterThreads) {
            try {
                waiterThread.join(2000);
            } catch (InterruptedException e) {
                System.out.println("Ошибка при завершении официантов");
            }
        }

        // Останавливаем кухню
        kitchen.shutdown();

        // Вывод статистики
        System.out.println("\nСТАТИСТИКА");
        System.out.println("Всего заказов создано: " + orderCounter.get());
        System.out.println("Заказов в очереди кухни: " + kitchenQueue.size());
        System.out.println("Официантов работало: " + waiterCount);
        System.out.println("Поваров работало: " + chefsCount);
        System.out.println("Размер очереди заказов: " + queueSize);

        System.out.println("\nРЕСТОРАН ЗАКРЫТ");

        scanner.close();

        // Завершение программы
        System.exit(0);
    }
}